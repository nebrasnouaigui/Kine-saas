import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { ECRAN_MOBILE } from '../../core/layout/utilisation-mobile';
import { LECTEUR, SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { ID_P2, resume } from '../../testing/patients.fixtures';
import { PagePatientResume } from '../../core/api/patient.models';
import { PatientsListeComponent } from './patients-liste.component';

const page = (content = [resume()], total = content.length): PagePatientResume => ({ content, page: 0, size: 10, totalElements: total });
const url = (r: { url: string }) => r.url === '/api/v1/patients';

describe('PatientsListeComponent', () => {
  let fixture: ComponentFixture<PatientsListeComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };

  async function monter(moi = SECRETAIRE, avecTraductions = false, mobile = false) {
    await TestBed.configureTestingModule({ imports: [PatientsListeComponent], providers: [...providersTest(), { provide: ECRAN_MOBILE, useValue: signal(mobile) }] }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    connecterEn(moi);
    if (avecTraductions) chargerTraductionsFr();
    fixture = TestBed.createComponent(PatientsListeComponent);
    el = fixture.nativeElement;
    await fixture.whenStable();
  }
  afterEach(() => http.verify());

  it('charge la liste et affiche une ligne par patient avec lien vers la fiche', async () => {
    await monter();
    http.expectOne(url).flush(page([resume(), resume({ id: ID_P2, nom: 'Imaginaire', prenom: 'Sami' })]));
    await maj();
    expect(el.querySelectorAll('[data-testid="patient-ligne"]').length).toBe(2);
    expect(q<HTMLAnchorElement>(`patient-lien-${ID_P2}`)?.getAttribute('href')).toBe(`/patients/${ID_P2}`);
    expect(q('patients-vide')).toBeNull();
  });

  it('pastille « fiche incomplète » avec les champs manquants renvoyés par le serveur, et « sans consentement »', async () => {
    await monter(SECRETAIRE, true);
    http.expectOne(url).flush(page([
      resume({ champsManquants: ['PIECE_IDENTITE', 'PRESCRIPTEUR_OU_PATHOLOGIE'], consentementRecueilli: false }),
      resume({ id: ID_P2 }),
    ]));
    await maj();
    const pastilles = el.querySelectorAll('[data-testid="patient-incomplete"]');
    expect(pastilles.length).toBe(1);
    expect(pastilles[0].getAttribute('aria-label')).toBe("Fiche incomplète : Pièce d'identité, Médecin prescripteur ou pathologie");
    expect(el.querySelector('[data-testid="patient-sans-consentement"]')?.textContent).toContain('Sans consentement');
    expect(el.querySelectorAll('[data-testid="patient-sans-consentement"]').length).toBe(1);
  });

  it('aucun patient : message dédié ; aucun résultat de recherche : autre message', async () => {
    await monter();
    http.expectOne(url).flush(page([], 0));
    await maj();
    expect(q('patients-vide')?.textContent).toContain('patients.videTexte');
    const champ = q<HTMLInputElement>('patients-recherche')!;
    champ.value = 'zzz';
    champ.dispatchEvent(new Event('input'));
    q<HTMLFormElement>('patients-recherche-form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
    const r = http.expectOne(url);
    expect(r.request.params.get('q')).toBe('zzz');
    r.flush(page([], 0));
    await maj();
    expect(q('patients-vide')?.textContent).toContain('patients.aucunResultat');
  });

  describe('S-UI-2 : liste de cartes sur téléphone, recherche en tête, « Prénom Nom »', () => {
    it('mobile : la recherche est AVANT la liste, une carte par patient (aucun tableau), lien et testid conservés', async () => {
      await monter(SECRETAIRE, true, true);
      http.expectOne(url).flush(page([resume(), resume({ id: ID_P2, nom: 'Imaginaire', prenom: 'Sami' })]));
      await maj();
      expect(q('patients-table')).toBeNull();
      expect(el.querySelectorAll('[data-testid="patient-carte"]')).toHaveLength(2);
      const ordre = Array.from(el.querySelectorAll('[data-testid="patients-recherche-form"], [data-testid="patient-carte"]'));
      expect(ordre[0].getAttribute('data-testid')).toBe('patients-recherche-form');
      expect(q(`patient-lien-${ID_P2}`)?.textContent?.trim()).toBe('Sami Imaginaire');
      expect(q<HTMLAnchorElement>(`patient-lien-${ID_P2}`)?.getAttribute('href')).toBe(`/patients/${ID_P2}`);
    });

    it('mobile : le téléphone et les pastilles (fiche incomplète, sans consentement) sont dans la carte', async () => {
      await monter(SECRETAIRE, true, true);
      http.expectOne(url).flush(page([resume({ champsManquants: ['PIECE_IDENTITE'], consentementRecueilli: false })]));
      await maj();
      const carte = q('patient-carte')!;
      expect(carte.textContent).toContain('00 000 101');
      expect(carte.querySelector('[data-testid="patient-incomplete"]')).not.toBeNull();
      expect(carte.querySelector('[data-testid="patient-sans-consentement"]')?.textContent).toContain('Sans consentement');
    });

    it('bureau : le tableau est conservé, nom affiché « Prénom Nom »', async () => {
      await monter(SECRETAIRE, true, false);
      http.expectOne(url).flush(page([resume({ id: ID_P2, nom: 'Imaginaire', prenom: 'Sami' })]));
      await maj();
      expect(q('patients-table')).not.toBeNull();
      expect(q('patient-carte')).toBeNull();
      expect(q(`patient-lien-${ID_P2}`)?.textContent?.trim()).toBe('Sami Imaginaire');
    });

    it('état vide d’un nouveau cabinet : titre, phrase et action principale « Ajouter un patient » (M2.4)', async () => {
      await monter(SECRETAIRE, true);
      http.expectOne(url).flush(page([], 0));
      await maj();
      expect(q('etat-vide-titre')?.textContent).toContain("Vous n'avez pas encore de patient.");
      expect(q('patients-vide')?.textContent).toContain('Ajoutez votre premier patient');
      expect(q('patients-vide-ajouter')?.textContent?.trim()).toBe('Ajouter un patient');
      expect(q('patients-vide')?.getAttribute('data-code')).toBe('PATIENTS');
    });

    it('état vide d’une recherche sans résultat : simple phrase, pas d’action d’ajout', async () => {
      await monter(SECRETAIRE, true);
      http.expectOne(url).flush(page([], 0));
      await maj();
      const champ = q<HTMLInputElement>('patients-recherche')!;
      champ.value = 'zzz';
      champ.dispatchEvent(new Event('input'));
      q<HTMLFormElement>('patients-recherche-form')!.dispatchEvent(new Event('submit'));
      await fixture.whenStable();
      http.expectOne(url).flush(page([], 0));
      await maj();
      expect(q('patients-vide')?.textContent).toContain('Aucun patient ne correspond');
      expect(q('patients-vide-ajouter')).toBeNull();
    });

    it('sans le droit d’écrire un patient : « À faire par le kiné : ajouter un patient », aucun bouton', async () => {
      await monter(LECTEUR, true);
      http.expectOne(url).flush(page([], 0));
      await maj();
      expect(q('patients-vide-ajouter')).toBeNull();
      expect(q('patients-vide')?.textContent).toContain('À faire par le kiné');
    });
  });

  it('erreur : message i18n et bouton réessayer qui relance', async () => {
    await monter();
    http.expectOne(url).flush({ status: 403, code: 'ACCES_REFUSE' }, { status: 403, statusText: 'Forbidden' });
    await maj();
    expect(q('patients-erreur')?.textContent).toContain('error.ACCES_REFUSE');
    q<HTMLButtonElement>('patients-reessayer')!.click();
    await fixture.whenStable();
    http.expectOne(url).flush(page());
    await maj();
    expect(q('patients-erreur')).toBeNull();
  });

  it('état de chargement visible pendant la requête', async () => {
    await monter();
    fixture.detectChanges();
    expect(q('patients-chargement')).toBeTruthy();
    http.expectOne(url).flush(page());
    await maj();
    expect(q('patients-chargement')).toBeNull();
  });

  it('le bouton « nouveau patient » exige PATIENT_ECRIRE', async () => {
    await monter();
    http.expectOne(url).flush(page());
    await maj();
    expect(q('patients-nouveau')).toBeTruthy();
  });

  it('lecture seule : pas de bouton « nouveau patient »', async () => {
    await monter(LECTEUR);
    http.expectOne(url).flush(page());
    await maj();
    expect(q('patients-nouveau')).toBeNull();
  });

  it('pagination : le paginateur est présent', async () => {
    await monter();
    http.expectOne(url).flush(page([resume()], 25));
    await maj();
    expect(q('patients-paginator')).toBeTruthy();
  });

  it('CSS en propriétés logiques (RTL) : ni left ni right', () => {
    const src = readFileSync(resolve(process.cwd(), 'src/app/features/patients/patients-liste.component.ts'), 'utf8');
    expect(src).not.toMatch(/\b(margin|padding)-(left|right)\b|\b(left|right)\s*:|text-align:\s*(left|right)/);
  });
});
