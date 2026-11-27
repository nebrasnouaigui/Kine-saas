import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { afterEach } from 'vitest';
import { Moi } from '../../core/api/models';
import { KINE, SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { ID_P1 } from '../../testing/patients.fixtures';
import { ID_PEC, ID_PEC_2, compteurs, page, resumePec } from '../../testing/pec.fixtures';
import { PecListeComponent } from './pec-liste.component';

describe('PecListeComponent (fiche patient, S4-16)', () => {
  let fixture: ComponentFixture<PecListeComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };

  async function monter(liste: unknown[], moi: Moi = KINE) {
    await TestBed.configureTestingModule({ imports: [PecListeComponent], providers: providersTest() }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    connecterEn(moi);
    chargerTraductionsFr();
    fixture = TestBed.createComponent(PecListeComponent);
    fixture.componentRef.setInput('patientId', ID_P1);
    fixture.componentRef.setInput('patientNom', 'Fictif Amel');
    el = fixture.nativeElement;
    await maj();
    const r = http.expectOne((x) => x.url === '/api/v1/pec');
    expect(r.request.params.get('patientId')).toBe(ID_P1);
    r.flush(page(liste));
    await maj();
  }
  afterEach(() => http.verify());

  it('chaque PEC : code, bureau « 13 (Ben Arous) », deux statuts distincts, compteurs, lien vers le détail avec aria-label contextuel', async () => {
    await monter([resumePec(), resumePec({ id: ID_PEC_2, code: '99/2026/0001', bureauCnam: '99', bureauCnamNom: null, statutAccord: 'EN_ATTENTE', compteurs: compteurs({ restantes: null, aPlanifier: null, autorisees: 0 }) })]);
    const l1 = q(`pec-ligne-${ID_PEC}`)!;
    expect(l1.textContent).toContain('13/2026/0001');
    expect(l1.textContent).toContain('13 (Ben Arous)');
    expect(l1.querySelector('[data-testid="pec-cycle"]')?.textContent).toContain('Brouillon');
    expect(l1.querySelector('[data-testid="pec-accord"]')?.textContent).toContain('Accord réduit : 8 séances sur 10'); // D-126 : tableaux 2.1 et 2.2 en mots
    expect(l1.querySelector('[data-testid="pec-restantes"]')?.textContent).toBe('5');
    const lien = q(`pec-ouvrir-${ID_PEC}`)!;
    expect(lien.getAttribute('href')).toBe(`/pec/${ID_PEC}`);
    expect(lien.getAttribute('aria-label')).toBe('Ouvrir la PEC 13/2026/0001');
    expect(q(`pec-ligne-${ID_PEC_2}`)!.textContent).toContain('99 (bureau inconnu)');
  });

  it('S4-5 : l’alerte « N séances restantes » apparaît dans la fiche seulement pour la PEC concernée', async () => {
    await monter([resumePec({ compteurs: compteurs({ restantes: 2, alerte: true }) }), resumePec({ id: ID_PEC_2, code: '13/2026/0002' })]);
    expect(q(`pec-ligne-${ID_PEC}`)!.querySelector('[data-testid="pec-alerte"]')?.textContent).toContain('2 séances restantes');
    expect(q(`pec-ligne-${ID_PEC_2}`)!.querySelector('[data-testid="pec-alerte"]')).toBeNull();
  });

  it('S4-16 : patient SANS PEC : ni compteur ni alerte ni erreur, et « Créer une PEC » reste disponible', async () => {
    await monter([]);
    expect(q('pec-aucune')?.textContent).toContain('Aucune prise en charge');
    expect(q('pec-compteurs')).toBeNull();
    expect(q('pec-alerte')).toBeNull();
    expect(q('pec-liste-erreur')).toBeNull();
    const creer = q('pec-creer')!;
    expect(creer.getAttribute('href')).toBe(`/patients/${ID_P1}/pec/nouveau`);
    expect(creer.getAttribute('aria-label')).toBe('Créer une PEC pour Fictif Amel');
  });

  it('la secrétaire voit les PEC en lecture seule : pas de « Créer une PEC »', async () => {
    await monter([resumePec()], SECRETAIRE);
    expect(q(`pec-ligne-${ID_PEC}`)).toBeTruthy();
    expect(q('pec-creer')).toBeNull();
  });

  it('une erreur de chargement est affichée sans casser la fiche, avec « Réessayer »', async () => {
    await TestBed.configureTestingModule({ imports: [PecListeComponent], providers: providersTest() }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    connecterEn(KINE);
    chargerTraductionsFr();
    fixture = TestBed.createComponent(PecListeComponent);
    fixture.componentRef.setInput('patientId', ID_P1);
    el = fixture.nativeElement;
    await maj();
    http.expectOne((x) => x.url === '/api/v1/pec').flush({ status: 500, code: 'ERREUR_INTERNE' }, { status: 500, statusText: 'KO' });
    await maj();
    expect(q('pec-liste-erreur')?.textContent).toContain('Une erreur est survenue');
    q('pec-liste-reessayer')!.click();
    http.expectOne((x) => x.url === '/api/v1/pec').flush(page([]));
  });
});
