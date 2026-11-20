import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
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

  async function monter(moi = SECRETAIRE, avecTraductions = false) {
    await TestBed.configureTestingModule({ imports: [PatientsListeComponent], providers: providersTest() }).compileComponents();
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
    expect(q('patients-vide')?.textContent).toContain('patients.aucunPatient');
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
