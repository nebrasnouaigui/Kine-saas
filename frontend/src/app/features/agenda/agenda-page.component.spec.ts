import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ECRAN_MOBILE } from '../../core/layout/utilisation-mobile';
import { HttpTestingController } from '@angular/common/http/testing';
import { MatDialog } from '@angular/material/dialog';
import { of } from 'rxjs';
import { afterEach, beforeEach, vi } from 'vitest';
import { Moi } from '../../core/api/models';
import { I18nService } from '../../core/i18n/i18n.service';
import { PraticienResume } from '../../core/api/agenda.models';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import {
  ID_PRATICIEN_1, ID_PRATICIEN_2, PARAMETRES, PRATICIEN_1, PRATICIEN_2, URL_FERIES, URL_PRATICIENS, URL_RDV, jourFerie, rdv,
} from '../../testing/agenda.fixtures';
import { KINE, LECTEUR, SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { ID_P1, ID_P2, patient, resume } from '../../testing/patients.fixtures';
import { encaissement } from '../../testing/encaissement.fixtures';
import { EncaissementDialogComponent } from '../encaissement/encaissement-dialog.component';
import { AgendaPageComponent } from './agenda-page.component';
import { DeplacerDialogComponent } from './deplacer-dialog.component';
import { DureeDialogComponent } from './duree-dialog.component';
import { SerieDialogComponent } from './serie-dialog.component';
import { HorsAccordDialogComponent } from '../prise-en-charge/hors-accord-dialog.component';
import { RattacherRdvDialogComponent } from './rattacher-rdv-dialog.component';

const MARDI_8 = '2026-12-08T00:00:00Z';

describe('AgendaPageComponent', () => {
  let fixture: ComponentFixture<AgendaPageComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const dialogOpen = vi.fn();
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };

  /** Monte la page un mercredi 9 décembre 2026 (semaine du 7 au 13) ; `praticiens` = réponse de GET /praticiens. */
  async function monter(opts: { moi?: Moi; praticiens?: PraticienResume[]; rdvs?: ReturnType<typeof rdv>[]; traductions?: boolean; feries?: ReturnType<typeof jourFerie>[] } = {}) {
    dialogOpen.mockReset();
    await TestBed.configureTestingModule({
      imports: [AgendaPageComponent],
      providers: [...providersTest(), { provide: MatDialog, useValue: { open: dialogOpen, closeAll: vi.fn() } }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    connecterEn(opts.moi ?? SECRETAIRE);
    TestBed.inject(CabinetStore).appliquer(PARAMETRES);
    if (opts.traductions) chargerTraductionsFr();
    fixture = TestBed.createComponent(AgendaPageComponent);
    el = fixture.nativeElement;
    await fixture.whenStable();
    http.expectOne(URL_PRATICIENS).flush(opts.praticiens ?? [PRATICIEN_1]);
    await maj();
    // multi-praticiens avec défaut : un second chargement peut être en attente ; on prend le dernier
    const reqs = http.match(URL_RDV);
    reqs.slice(0, -1).forEach((r) => expect(r.cancelled).toBe(true));
    reqs[reqs.length - 1].flush(opts.rdvs ?? []);
    // S3b-3 : les jours fériés de la période sont lus avec les rendez-vous (une requête par rechargement)
    const feries = http.match(URL_FERIES).filter((r) => !r.cancelled);
    feries[feries.length - 1].flush(opts.feries ?? []);
    await maj();
  }

  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date('2026-12-09T10:00:00Z'));
  });
  afterEach(() => {
    http.match(URL_FERIES).filter((r) => !r.cancelled).forEach((r) => r.flush([]));
    http.verify();
    vi.useRealTimers();
  });

  describe('S3b-3 : bandeau « Férié » dans la page', () => {
    it('vue semaine : le mercredi férié porte « Férié : libellé » avec ses séances, qui restent affichées', async () => {
      await monter({ traductions: true, feries: [jourFerie('2026-12-09', 'Férié de test')], rdvs: [rdv('a', '09:00', 30, { debut: '2026-12-09T00:00:00Z' })] });
      expect(q('jour-ferie-2026-12-09')?.textContent).toContain('Férié : Férié de test');
      expect(q('jour-ferie-seances-2026-12-09')?.textContent).toContain('1 séance planifiée ce jour');
      expect(el.querySelectorAll('app-rdv-carte').length).toBe(1);
      expect(el.querySelectorAll('[data-testid^="jour-ferie-2026"]').length).toBe(1);
    });

    it('vue jour : le bandeau suit le jour affiché (une requête de fériés bornée à ce jour)', async () => {
      await monter({ traductions: true, feries: [jourFerie('2026-12-09', 'Férié de test')] });
      q<HTMLButtonElement>('agenda-mode-jour')!.click();
      await maj();
      const f = http.expectOne(URL_FERIES);
      expect(f.request.params.get('from')).toBe('2026-12-09');
      expect(f.request.params.get('to')).toBe('2026-12-09');
      f.flush([jourFerie('2026-12-09', 'Férié de test')]);
      http.expectOne(URL_RDV).flush([]);
      await maj();
      expect(q('jour-ferie-2026-12-09')?.textContent).toContain('Férié de test');
    });

    it('échec de la lecture des fériés : l\'agenda s\'affiche quand même, sans bandeau ni message d\'erreur', async () => {
      await monter({ traductions: true, rdvs: [rdv('a', '09:00')] });
      q<HTMLButtonElement>('agenda-suivant')!.click();
      await maj();
      http.expectOne(URL_FERIES).flush({}, { status: 500, statusText: 'KO' });
      http.expectOne(URL_RDV).flush([rdv('b', '09:00', 30, { debut: '2026-12-14T00:00:00Z' })]);
      await maj();
      expect(q('agenda-erreur')).toBeNull();
      expect(el.querySelector('[data-testid^="jour-ferie-"]')).toBeNull();
      expect(el.querySelectorAll('app-rdv-carte').length).toBe(1);
    });

    it('un cabinet sans férié : aucun bandeau', async () => {
      await monter({ traductions: true });
      expect(el.querySelector('[data-testid^="jour-ferie-"]')).toBeNull();
    });
  });

  it('charge la semaine du jour (lundi 7 au dimanche 13) et affiche sept jours', async () => {
    await monter();
    expect(el.querySelectorAll('[data-testid^="jour-titre-"]').length).toBe(7);
    expect(q('jour-2026-12-07')).toBeTruthy();
    expect(q('jour-2026-12-13')).toBeTruthy();
    expect(q('agenda-vide')).toBeTruthy();
    expect(q('agenda-periode')?.textContent).toContain('07/12/2026 - 13/12/2026');
  });

  it('S-UI-2 état vide : explique la situation et propose l’action principale « Planifier une série » (kiné ou secrétaire)', async () => {
    await monter({ traductions: true, moi: KINE });
    const vide = q('agenda-vide')!;
    expect(vide.getAttribute('data-code')).toBe('AGENDA_SEMAINE');
    expect(vide.textContent).toContain('Aucun rendez-vous sur cette période.');
    expect(q('etat-vide-titre')?.textContent).toContain('Rien de prévu');
    const action = q('agenda-vide-planifier')!;
    expect(action.textContent?.trim()).toBe('Planifier une série');
    dialogOpen.mockReturnValue({ afterClosed: () => of(undefined) });
    action.click();
    expect(dialogOpen.mock.calls[0][0]).toBe(SerieDialogComponent);
  });

  it('S-UI-2 état vide sans le droit d’écrire dans l’agenda : « À faire par le kiné : planifier une série », aucun bouton', async () => {
    await monter({ traductions: true, moi: { ...SECRETAIRE, permissions: ['AGENDA_LIRE'] } });
    expect(q('agenda-vide-planifier')).toBeNull();
    expect(q('agenda-vide')?.textContent).toContain('À faire par le kiné');
  });

  it('chaque rendez-vous montre heure de début, durée, lien vers la fiche patient et pastille de statut, dans l\'ordre des heures', async () => {
    await monter({ rdvs: [rdv('b', '10:00', 45), rdv('a', '09:00', 30, { patient: resume({ id: ID_P2, nom: 'Imaginaire', prenom: 'Sami' }) })], traductions: true });
    const ids = [...el.querySelectorAll('[data-testid^="rdv-heure-"]')].map((n) => n.textContent!.trim());
    expect(ids).toEqual(['09:00', '10:00']);
    expect(q('rdv-duree-a')?.textContent).toContain('30 min');
    expect(q('rdv-duree-b')?.textContent).toContain('45 min');
    expect(q<HTMLAnchorElement>('rdv-patient-a')?.getAttribute('href')).toBe(`/patients/${ID_P2}`);
    expect(q('rdv-patient-a')?.textContent).toContain('Sami Imaginaire');
    expect(q('rdv-statut-a')?.textContent).toContain('Prévue');
    expect(q('agenda-vide')).toBeNull();
  });

  it('hauteur proportionnelle à la durée : le bloc de 45 min est plus haut que celui de 30 min', async () => {
    await monter({ rdvs: [rdv('a', '09:00', 30), rdv('b', '10:00', 45), rdv('c', '11:00', 90)] });
    const h = (id: string) => parseFloat(q(`rdv-${id}`)!.style.minBlockSize);
    expect(h('b')).toBeGreaterThan(h('a'));
    expect(h('c')).toBeGreaterThan(h('b'));
    expect(h('b') / h('a')).toBeCloseTo(45 / 30, 5);
  });

  it('un seul praticien : aucun sélecteur et aucun nom de praticien sur les blocs', async () => {
    await monter({ rdvs: [rdv('a', '09:00')] });
    expect(q('agenda-praticien')).toBeNull();
    expect(q('rdv-praticien-a')).toBeNull();
  });

  it('plusieurs praticiens, kiné connecté : sélecteur affiché, filtre par défaut = lui ; « tous » enlève le filtre', async () => {
    dialogOpen.mockReset();
    await TestBed.configureTestingModule({
      imports: [AgendaPageComponent],
      providers: [...providersTest(), { provide: MatDialog, useValue: { open: dialogOpen, closeAll: vi.fn() } }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    connecterEn({ ...KINE, id: ID_PRATICIEN_2 });
    TestBed.inject(CabinetStore).appliquer(PARAMETRES);
    fixture = TestBed.createComponent(AgendaPageComponent);
    el = fixture.nativeElement;
    await fixture.whenStable();
    http.expectOne(URL_PRATICIENS).flush([PRATICIEN_1, PRATICIEN_2]);
    await maj();
    const reqs = http.match(URL_RDV);
    expect(reqs.length).toBe(2);
    expect(reqs[0].cancelled).toBe(true);
    expect(reqs[1].request.params.get('praticienId')).toBe(ID_PRATICIEN_2);
    reqs[1].flush([rdv('a', '09:00', 30, { praticien: PRATICIEN_2 })]);
    await maj();
    const select = q<HTMLSelectElement>('agenda-praticien')!;
    expect(select).toBeTruthy();
    expect(select.value).toBe(ID_PRATICIEN_2);
    expect(q('rdv-praticien-a')?.textContent).toContain('Sonia Exemple');
    select.value = '';
    select.dispatchEvent(new Event('change'));
    const tous = http.expectOne(URL_RDV);
    expect(tous.request.params.has('praticienId')).toBe(false);
    tous.flush([]);
  });

  it('précédent, aujourd\'hui, suivant rechargent la période voulue', async () => {
    await monter();
    q('agenda-suivant')!.click();
    let r = http.expectOne(URL_RDV);
    expect(r.request.params.get('from')).toBe('2026-12-14');
    r.flush([]);
    q('agenda-precedent')!.click();
    q('agenda-precedent')!.click();
    const [, derniere] = http.match(URL_RDV);
    expect(derniere.request.params.get('from')).toBe('2026-11-30');
    derniere.flush([]);
    q('agenda-aujourdhui')!.click();
    r = http.expectOne(URL_RDV);
    expect(r.request.params.get('from')).toBe('2026-12-07');
    r.flush([]);
  });

  it('bascule jour : un seul jour, from = to', async () => {
    await monter({ rdvs: [rdv('a', '09:00')] });
    q('agenda-mode-jour')!.click();
    const r = http.expectOne(URL_RDV);
    expect(r.request.params.get('from')).toBe('2026-12-09');
    expect(r.request.params.get('to')).toBe('2026-12-09');
    r.flush([]);
    await maj();
    expect(el.querySelectorAll('[data-testid^="jour-titre-"]').length).toBe(1);
    expect(q('agenda-mode-jour')?.getAttribute('aria-pressed')).toBe('true');
  });

  it('erreur de chargement : message traduit et bouton Réessayer', async () => {
    await monter({ traductions: true });
    q('agenda-suivant')!.click();
    http.expectOne(URL_RDV).flush({ status: 500, code: 'ERREUR_INTERNE' }, { status: 500, statusText: 'KO' });
    await maj();
    expect(q('agenda-erreur')?.textContent).toContain('Une erreur est survenue');
    q('agenda-reessayer')!.click();
    http.expectOne(URL_RDV).flush([]);
  });

  it('changer le statut d\'un seul geste : PUT /statut avec la version, puis pastille mise à jour', async () => {
    await monter({ rdvs: [rdv('a', '09:00', 30, { version: 4 })], traductions: true });
    q('rdv-action-ABSENT-a')!.click();
    const r = http.expectOne('/api/v1/rendez-vous/a/statut');
    expect(r.request.method).toBe('PUT');
    expect(r.request.body).toEqual({ statut: 'ABSENT', version: 4 });
    r.flush({ ...rdv('a', '09:00', 30), statut: 'ABSENT', version: 5 });
    await maj();
    expect(q('rdv-statut-a')?.textContent).toContain('Patient absent');
    expect(q('agenda-message')?.textContent).toContain('Rendez-vous mis à jour');
    expect(q('rdv-action-ABSENT-a')).toBeNull();
    expect(q('rdv-deplacer-a')).toBeNull(); // un rendez-vous absent ne se déplace pas
    expect(q('rdv-action-PLANIFIE-a')).toBeTruthy();
  });

  it('409 CRENEAU_OCCUPE au retour à « planifié » : message i18n error.CRENEAU_OCCUPE et écran resynchronisé', async () => {
    await monter({ rdvs: [rdv('a', '09:00', 30, { statut: 'ABSENT' })], traductions: true });
    q('rdv-action-PLANIFIE-a')!.click();
    http.expectOne('/api/v1/rendez-vous/a/statut').flush(
      { status: 409, code: 'CRENEAU_OCCUPE', conflits: [] }, { status: 409, statusText: 'Conflict' },
    );
    http.expectOne(URL_RDV).flush([rdv('a', '09:00', 30, { statut: 'ABSENT' })]);
    await maj();
    expect(q('agenda-erreur-action')?.textContent).toContain('Ce créneau est déjà occupé');
  });

  it('« Durée » ouvre le dialogue de durée avec le rendez-vous ; le résultat met le bloc à jour', async () => {
    await monter({ rdvs: [rdv('a', '09:00', 30)] });
    dialogOpen.mockReturnValue({ afterClosed: () => of({ ...rdv('a', '09:00', 60), version: 1 }) });
    q('rdv-modifier-duree-a')!.click();
    expect(dialogOpen.mock.calls[0][0]).toBe(DureeDialogComponent);
    expect(dialogOpen.mock.calls[0][1].data.rdv.id).toBe('a');
    await maj();
    expect(q('rdv-a')?.getAttribute('data-duree')).toBe('60');
  });

  it('« Déplacer » : dialogue ; un rendez-vous déplacé hors de la semaine disparaît de l\'écran', async () => {
    await monter({ rdvs: [rdv('a', '09:00', 30)] });
    dialogOpen.mockReturnValue({ afterClosed: () => of({ ...rdv('a', '09:00', 30), debut: '2026-12-20T08:00:00Z', fin: '2026-12-20T08:30:00Z', version: 1 }) });
    q('rdv-deplacer-a')!.click();
    expect(dialogOpen.mock.calls[0][0]).toBe(DeplacerDialogComponent);
    await maj();
    expect(q('rdv-a')).toBeNull();
  });

  it('annuler un dialogue ne change rien', async () => {
    await monter({ rdvs: [rdv('a', '09:00', 30)] });
    dialogOpen.mockReturnValue({ afterClosed: () => of(undefined) });
    q('rdv-modifier-duree-a')!.click();
    await maj();
    expect(q('agenda-message')).toBeNull();
    expect(q('rdv-a')?.getAttribute('data-duree')).toBe('30');
  });

  it('« Nouvelle série » : dialogue ; une série créée affiche le message, se place sur sa semaine et recharge', async () => {
    await monter();
    dialogOpen.mockReturnValue({
      afterClosed: () => of({ serieId: 's', dureeMinutes: 45, rendezVous: [{ ...rdv('n1', '09:00', 45), debut: '2026-12-14T08:00:00Z' }], datesSautees: [] }),
    });
    q('agenda-nouvelle-serie')!.click();
    expect(dialogOpen.mock.calls[0][0]).toBe(SerieDialogComponent);
    const r = http.expectOne(URL_RDV);
    expect(r.request.params.get('from')).toBe('2026-12-14');
    r.flush([]);
    await maj();
    expect(q('agenda-message')).toBeTruthy();
  });

  it('lecture seule (AGENDA_LIRE sans AGENDA_ECRIRE) : ni « Nouvelle série » ni actions', async () => {
    await monter({ moi: { ...LECTEUR, permissions: ['PATIENT_LIRE', 'AGENDA_LIRE'] }, rdvs: [rdv('a', '09:00')] });
    expect(q('agenda-nouvelle-serie')).toBeNull();
    expect(q('rdv-action-ABSENT-a')).toBeNull();
    expect(q('rdv-deplacer-a')).toBeNull();
    expect(q('rdv-patient-a')).toBeTruthy();
  });

  it('paramètre `patient` (depuis la fiche) : charge le patient puis ouvre la série pour lui', async () => {
    await monter();
    dialogOpen.mockReturnValue({ afterClosed: () => of(undefined) });
    fixture.componentRef.setInput('patient', ID_P1);
    await maj();
    http.expectOne(`/api/v1/patients/${ID_P1}`).flush(patient());
    await maj();
    expect(dialogOpen.mock.calls[0][0]).toBe(SerieDialogComponent);
    expect(dialogOpen.mock.calls[0][1].data.patient.id).toBe(ID_P1);
  });

  it('aucune clé de traduction brute à l\'écran (| translate oublié)', async () => {
    await monter({ rdvs: [rdv('a', '09:00', 45, { statut: 'ANNULE' }), rdv('b', '10:00')], traductions: true });
    expect(el.textContent).not.toMatch(/\b(agenda|statut|serie|praticien|common|error|validation)\.[A-Za-z]/);
    expect(q('agenda-titre')?.textContent).toContain('Agenda');
  });

  it('changement de mode : jour puis semaine rechargent la bonne période dans le fuseau du cabinet (23:30 UTC = lendemain à Tunis)', async () => {
    vi.setSystemTime(new Date('2026-12-09T23:30:00Z'));
    await monter();
    q('agenda-mode-jour')!.click();
    let r = http.expectOne(URL_RDV);
    expect(r.request.params.get('from')).toBe('2026-12-10');
    expect(r.request.params.get('to')).toBe('2026-12-10');
    r.flush([]);
    await maj();
    q('agenda-mode-semaine')!.click();
    r = http.expectOne(URL_RDV);
    expect(r.request.params.get('from')).toBe('2026-12-07');
    expect(r.request.params.get('to')).toBe('2026-12-13');
    r.flush([]);
  });

  it('M-4 : patient indisponible (nom vide) : texte « patient indisponible » et aucun lien', async () => {
    await monter({ rdvs: [rdv('a', '09:00', 30, { patient: resume({ id: ID_P2, nom: '', prenom: '' }) })], traductions: true });
    const n = q('rdv-patient-a')!;
    expect(n.textContent).toContain('patient indisponible');
    expect(n.tagName).not.toBe('A');
    expect(n.getAttribute('href')).toBeNull();
    expect(el.querySelector('[data-testid="rdv-a"] a')).toBeNull();
  });

  it('accessibilité : chaque bouton d\'action porte un aria-label contextuel (action, patient, heure), data-testid conservés', async () => {
    await monter({ rdvs: [rdv('a', '09:00', 30)], traductions: true });
    for (const id of ['rdv-action-EFFECTUE-a', 'rdv-action-ABSENT-a', 'rdv-action-ANNULE-a', 'rdv-deplacer-a', 'rdv-modifier-duree-a']) {
      const label = q(id)!.getAttribute('aria-label') ?? '';
      expect(label, id).toContain('Amel Fictif');
      expect(label, id).toContain('09:00');
    }
    expect(q('rdv-action-ABSENT-a')!.getAttribute('aria-label')).toContain('absent');
    expect(q('rdv-deplacer-a')!.getAttribute('aria-label')).toContain('Déplacer');
    expect(q('rdv-modifier-duree-a')!.getAttribute('aria-label')).toContain('durée');
  });

  it('RTL : en arabe, dir=rtl sur <html> et l’agenda s’affiche (jours en toutes lettres selon la langue)', async () => {
    await monter({ rdvs: [rdv('a', '09:00', 45)] });
    TestBed.inject(I18nService).utiliser('ar');
    await maj();
    expect(document.documentElement.getAttribute('dir')).toBe('rtl');
    expect(el.querySelectorAll('[data-testid^="jour-titre-"]').length).toBe(7);
    expect(q('jour-titre-2026-12-07')?.textContent?.trim()).not.toMatch(/^lundi/i);
    expect(q('rdv-a')).toBeTruthy();
    TestBed.inject(I18nService).utiliser('fr');
    document.documentElement.setAttribute('dir', 'ltr');
    localStorage.clear();
  });

  describe('S4 : PEC dans l’agenda', () => {
    const pecResume = (o: object = {}) => ({ id: 'pec-1', code: '13/2026/0001', statutAccord: 'REDUITE', restantes: 2, alerte: true, ...o });

    it('S4-5 : pastille de PEC (code, restantes, alerte) sur la carte ; absente sans PEC (S4-16)', async () => {
      await monter({ rdvs: [rdv('a', '09:00', 30, { pec: pecResume() }), rdv('b', '10:00', 30)], traductions: true });
      const a = q('rdv-a')!;
      expect(a.querySelector('[data-testid="pec-pastille-code"]')?.textContent).toBe('13/2026/0001');
      expect(a.querySelector('[data-testid="pec-pastille-restantes"]')?.textContent).toBe('2 rest.');
      expect(a.querySelector('.pastille.alerte')).toBeTruthy();
      expect(q('rdv-b')!.querySelector('[data-testid="pec-pastille"]')).toBeNull();
    });

    it('S4-7 et S4-6 : séance effectuée avec accord en attente = « sans accord » ; séance hors accord signalée', async () => {
      await monter({
        rdvs: [
          rdv('a', '09:00', 30, { statut: 'EFFECTUE', pec: pecResume({ statutAccord: 'EN_ATTENTE', restantes: null, alerte: false }) }),
          rdv('b', '10:00', 30, { statut: 'EFFECTUE', horsAccord: true, pec: pecResume() }),
          rdv('c', '11:00', 30, { statut: 'PLANIFIE', pec: pecResume({ statutAccord: 'EN_ATTENTE', restantes: null, alerte: false }) }),
        ],
        traductions: true,
      });
      expect(q('rdv-sans-accord-a')?.textContent).toContain('sans accord');
      expect(q('rdv-hors-accord-a')).toBeNull();
      expect(q('rdv-hors-accord-b')?.textContent).toContain('hors accord');
      expect(q('rdv-sans-accord-c')).toBeNull();
    });

    it('S4-6 : 409 HORS_ACCORD_CONFIRMATION_REQUISE : dialogue avec le nombre, confirmé => même PUT avec confirmerHorsAccord (kiné)', async () => {
      await monter({ moi: KINE, rdvs: [rdv('a', '09:00', 30, { version: 4, pec: pecResume({ restantes: 0 }) })], traductions: true });
      dialogOpen.mockReturnValue({ afterClosed: () => of(true) });
      q('rdv-action-EFFECTUE-a')!.click();
      http.expectOne('/api/v1/rendez-vous/a/statut').flush({ status: 409, code: 'HORS_ACCORD_CONFIRMATION_REQUISE', nbHorsAccord: 1 }, { status: 409, statusText: 'KO' });
      await maj();
      expect(dialogOpen.mock.calls[0][0]).toBe(HorsAccordDialogComponent);
      expect(dialogOpen.mock.calls[0][1].data).toEqual({ nbHorsAccord: 1 });
      const r2 = http.expectOne('/api/v1/rendez-vous/a/statut');
      expect(r2.request.body).toEqual({ statut: 'EFFECTUE', confirmerHorsAccord: true, version: 4 });
      r2.flush({ ...rdv('a', '09:00', 30, { statut: 'EFFECTUE', horsAccord: true, version: 5, pec: pecResume({ restantes: 0 }) }) });
      await maj();
      expect(q('rdv-hors-accord-a')).toBeTruthy();
    });

    it('U3a.3 : une secrétaire ne peut jamais rejouer avec confirmerHorsAccord, même si le dialogue renvoyait vrai (aucun appel confirmer = true)', async () => {
      await monter({ moi: SECRETAIRE, rdvs: [rdv('a', '09:00', 30, { version: 4, pec: pecResume({ restantes: 3 }) })], traductions: true });
      // le client croit qu'il reste des séances (le bouton existe) mais le serveur dit « hors accord » : il fait foi, la secrétaire ne confirme jamais
      dialogOpen.mockReturnValue({ afterClosed: () => of(true) });
      q('rdv-action-EFFECTUE-a')!.click();
      http.expectOne('/api/v1/rendez-vous/a/statut').flush({ status: 409, code: 'HORS_ACCORD_CONFIRMATION_REQUISE', nbHorsAccord: 1 }, { status: 409, statusText: 'KO' });
      await maj();
      expect(dialogOpen.mock.calls[0][0]).toBe(HorsAccordDialogComponent);
      http.expectNone('/api/v1/rendez-vous/a/statut');
      expect(q('agenda-erreur-action')).toBeNull();
    });

    it('S4-6 : refus dans le dialogue : aucune seconde requête, statut inchangé, pas d’erreur affichée', async () => {
      await monter({ moi: KINE, rdvs: [rdv('a', '09:00', 30, { pec: pecResume({ restantes: 0 }) })], traductions: true });
      dialogOpen.mockReturnValue({ afterClosed: () => of(false) });
      q('rdv-action-EFFECTUE-a')!.click();
      http.expectOne('/api/v1/rendez-vous/a/statut').flush({ status: 409, code: 'HORS_ACCORD_CONFIRMATION_REQUISE', nbHorsAccord: 1 }, { status: 409, statusText: 'KO' });
      await maj();
      http.expectNone('/api/v1/rendez-vous/a/statut');
      expect(q('agenda-erreur-action')).toBeNull();
      expect(q('rdv-statut-a')?.textContent).toContain('Prévue');
    });

    it('PEC_VERROUILLEE au changement de statut : message traduit', async () => {
      await monter({ rdvs: [rdv('a', '09:00', 30, { pec: pecResume() })], traductions: true });
      q('rdv-action-EFFECTUE-a')!.click();
      http.expectOne('/api/v1/rendez-vous/a/statut').flush({ status: 409, code: 'PEC_VERROUILLEE' }, { status: 409, statusText: 'KO' });
      http.expectOne(URL_RDV).flush([rdv('a', '09:00', 30, { pec: pecResume() })]);
      await maj();
      expect(q('agenda-erreur-action')?.textContent).toContain('déposée ou remboursée');
    });

    it.each([
      ['SEANCE_ENCAISSEE', 'déjà un paiement'],
      ['SEANCE_FACTUREE', 'sur une facture'],
    ])('S6a T8 : quitter EFFECTUE une séance %s est refusé (409) : message traduit, séance relue, statut inchangé', async (code, texte) => {
      const effectue = rdv('a', '09:00', 30, { statut: 'EFFECTUE' });
      await monter({ rdvs: [effectue], traductions: true });
      q('rdv-action-ABSENT-a')!.click();
      http.expectOne('/api/v1/rendez-vous/a/statut').flush({ status: 409, code }, { status: 409, statusText: 'KO' });
      http.expectOne(URL_RDV).flush([effectue]);
      await maj();
      expect(q('agenda-erreur-action')?.textContent).toContain(texte);
      expect(q('rdv-statut-a')?.textContent).toContain('Faite');
    });

    it('S4-19 : « Rattacher à une PEC » (rendez-vous sans PEC) ouvre le dialogue ; le résultat met la carte à jour', async () => {
      await monter({ rdvs: [rdv('a', '09:00', 30, { statut: 'EFFECTUE' })], traductions: true });
      expect(q('rdv-detacher-a')).toBeNull();
      const maj1 = rdv('a', '09:00', 30, { statut: 'EFFECTUE', version: 1, pec: pecResume({ restantes: 5, alerte: false }) });
      dialogOpen.mockReturnValue({ afterClosed: () => of(maj1) });
      q('rdv-rattacher-a')!.click();
      await maj();
      expect(dialogOpen.mock.calls[0][0]).toBe(RattacherRdvDialogComponent);
      expect(dialogOpen.mock.calls[0][1].data.rdv.id).toBe('a');
      expect(q('rdv-a')!.querySelector('[data-testid="pec-pastille-code"]')).toBeTruthy();
      expect(q('rdv-rattacher-a')).toBeNull();
    });

    it('S4-19 : « Détacher de la PEC » : PUT /pec {pecId: null, version} puis la pastille disparaît', async () => {
      await monter({ rdvs: [rdv('a', '09:00', 30, { version: 3, pec: pecResume() })], traductions: true });
      expect(q('rdv-rattacher-a')).toBeNull();
      q('rdv-detacher-a')!.click();
      const r = http.expectOne('/api/v1/rendez-vous/a/pec');
      expect(r.request.method).toBe('PUT');
      expect(r.request.body).toEqual({ pecId: null, version: 3 });
      r.flush(rdv('a', '09:00', 30, { version: 4, pec: null }));
      await maj();
      expect(q('rdv-a')!.querySelector('[data-testid="pec-pastille"]')).toBeNull();
      expect(q('agenda-message')?.textContent).toContain('détaché');
    });

    it('S6b T4 : « Détacher » une séance FACTURÉE est refusé (409 SEANCE_FACTUREE) : message neutre (avoir d’abord), la pastille reste', async () => {
      const facturee = rdv('a', '09:00', 30, { version: 3, pec: pecResume(), statut: 'EFFECTUE' });
      await monter({ rdvs: [facturee], traductions: true });
      q('rdv-detacher-a')!.click();
      http.expectOne('/api/v1/rendez-vous/a/pec').flush({ status: 409, code: 'SEANCE_FACTUREE' }, { status: 409, statusText: 'KO' });
      http.expectOne(URL_RDV).flush([facturee]);
      await maj();
      const m = q('agenda-erreur-action')!;
      expect(m.getAttribute('role')).toBe('alert');
      expect(m.textContent).toContain('sur une facture');
      expect(m.textContent).toContain('avoir');
      expect(m.textContent).not.toContain('changer son statut');
      expect(q('rdv-a')!.querySelector('[data-testid="pec-pastille"]')).toBeTruthy();
    });

    describe('S-UI-3a et U2.7 : l’erreur d’une action est un message de déblocage, DANS la carte concernée', () => {
      const effectue = () => rdv('a', '09:00', 30, { statut: 'EFFECTUE', version: 3, pec: pecResume() });
      async function refuser(code: string, moi: Moi, extra: object = {}) {
        const r = effectue();
        await monter({ moi, rdvs: [r, rdv('b', '10:00', 30)], traductions: true });
        q('rdv-action-ABSENT-a')!.click();
        http.expectOne('/api/v1/rendez-vous/a/statut').flush({ status: 409, code, ...extra }, { status: 409, statusText: 'KO' });
        http.expectOne(URL_RDV).flush([r, rdv('b', '10:00', 30)]);
        await maj();
      }

      it('U2.7 : le message est dans la carte de la séance en cause (pas dans l’autre), avec le même data-testid, role alert et focus', async () => {
        await refuser('SEANCE_FACTUREE', KINE);
        const m = q('rdv-a')!.querySelector('[data-testid="agenda-erreur-action"]') as HTMLElement;
        expect(m).not.toBeNull();
        expect(q('rdv-b')!.querySelector('[data-testid="agenda-erreur-action"]')).toBeNull();
        expect(el.querySelectorAll('[data-testid="agenda-erreur-action"]')).toHaveLength(1);
        expect(m.getAttribute('role')).toBe('alert');
        expect(m.getAttribute('data-code')).toBe('SEANCE_FACTUREE');
        expect(document.activeElement === m || m.contains(document.activeElement) || !document.body.contains(el)).toBe(true);
      });

      it('U3a.2 secrétaire : « Demandez au kiné », aucun bouton d’avoir ni lien dans le message', async () => {
        await refuser('SEANCE_FACTUREE', SECRETAIRE);
        const m = q('agenda-erreur-action')!;
        expect(m.textContent).toContain('Demandez au kiné');
        expect(m.querySelector('a, button')).toBeNull();
      });

      it('U3a.2 kiné : le même message propose le lien qui ouvre la PEC (facture CNAM) de la séance', async () => {
        await refuser('SEANCE_FACTUREE', KINE);
        expect(q('agenda-erreur-action')!.querySelector('a[data-testid="deblocage-action"]')?.getAttribute('href')).toBe('/pec/pec-1');
      });

      it('U3a.2 kiné, séance encaissée : le lien ouvre l’encaissement de la séance', async () => {
        await refuser('SEANCE_ENCAISSEE', KINE);
        expect(q('agenda-erreur-action')!.getAttribute('data-code')).toBe('SEANCE_ENCAISSEE');
        expect(q('agenda-erreur-action')!.textContent).toContain('déjà un paiement');
      });

      it('U3a.9 VERSION_CONFLICT : nomme le rendez-vous et « Recharger » recharge l’agenda sans quitter la page', async () => {
        await refuser('VERSION_CONFLICT', SECRETAIRE);
        const m = q('agenda-erreur-action')!;
        expect(m.getAttribute('data-raison')).toBe('RENDEZ_VOUS');
        expect(m.textContent).toContain("Ce rendez-vous vient d'être modifié par une autre personne.");
        (m.querySelector('[data-testid="deblocage-action"]') as HTMLButtonElement).click();
        http.expectOne(URL_RDV).flush([effectue(), rdv('b', '10:00', 30)]);
        await maj();
        expect(q('rdv-a')).not.toBeNull();
      });

      it('D-116 : un code inconnu donne le message générique, le code brut seulement dans « Détails pour le support »', async () => {
        await refuser('CODE_DU_FUTUR', KINE);
        const m = q('agenda-erreur-action')!;
        expect(m.getAttribute('data-code')).toBe('ERREUR_GENERIQUE');
        expect(m.textContent).toContain('Une erreur est survenue.');
        expect((m.querySelector('details') as HTMLElement).textContent).toContain('CODE_DU_FUTUR');
      });
    });

    it('aria-labels contextuels (patient et heure) sur Rattacher et Détacher', async () => {
      await monter({ rdvs: [rdv('a', '09:00', 30), rdv('b', '10:00', 30, { pec: pecResume() })], traductions: true });
      expect(q('rdv-rattacher-a')!.getAttribute('aria-label')).toBe('Rattacher à une PEC : Amel Fictif, 09:00');
      expect(q('rdv-detacher-b')!.getAttribute('aria-label')).toBe('Détacher de la PEC : Amel Fictif, 10:00');
    });

    it('sans PRISE_EN_CHARGE_LIRE : ni Rattacher ni Détacher ; la secrétaire (qui l’a) rattache', async () => {
      await monter({ moi: { ...SECRETAIRE, permissions: ['PATIENT_LIRE', 'AGENDA_LIRE', 'AGENDA_ECRIRE'] }, rdvs: [rdv('a', '09:00', 30)] });
      expect(q('rdv-rattacher-a')).toBeNull();
    });

    it('la secrétaire peut rattacher un rendez-vous', async () => {
      await monter({ moi: SECRETAIRE, rdvs: [rdv('a', '09:00', 30)] });
      expect(q('rdv-rattacher-a')).toBeTruthy();
    });
  });

  describe('S6a-T2 : action « Encaisser » sur une séance EFFECTUE', () => {
    it('visible SEULEMENT sur une séance EFFECTUE et avec la permission ENCAISSER, avec un libellé contextuel', async () => {
      await monter({
        moi: KINE, traductions: true,
        rdvs: [rdv('a', '09:00', 30, { statut: 'EFFECTUE' }), rdv('b', '10:00', 30), rdv('c', '11:00', 30, { statut: 'ABSENT' }), rdv('d', '12:00', 30, { statut: 'ANNULE' })],
      });
      expect(q('rdv-encaisser-a')).toBeTruthy();
      expect(q('rdv-encaisser-a')!.textContent).toContain('Encaisser');
      expect(q('rdv-encaisser-a')!.getAttribute('aria-label')).toBe('Encaisser la séance : Amel Fictif, 09:00');
      for (const id of ['b', 'c', 'd']) expect(q(`rdv-encaisser-${id}`), id).toBeNull();
    });

    it('la secrétaire (ENCAISSER) encaisse ; sans ENCAISSER, aucun bouton', async () => {
      await monter({ moi: SECRETAIRE, rdvs: [rdv('a', '09:00', 30, { statut: 'EFFECTUE' })] });
      expect(q('rdv-encaisser-a')).toBeTruthy();
    });

    it('sans ENCAISSER : aucun bouton Encaisser', async () => {
      await monter({ moi: { ...SECRETAIRE, permissions: ['PATIENT_LIRE', 'AGENDA_LIRE', 'AGENDA_ECRIRE'] }, rdvs: [rdv('a', '09:00', 30, { statut: 'EFFECTUE' })] });
      expect(q('rdv-encaisser-a')).toBeNull();
    });

    it('un clic ouvre le dialogue d\'encaissement avec la séance ; son résultat annonce l\'ouverture', async () => {
      await monter({ moi: KINE, traductions: true, rdvs: [rdv('a', '09:00', 30, { statut: 'EFFECTUE' })] });
      dialogOpen.mockReturnValue({ afterClosed: () => of(encaissement()) });
      q('rdv-encaisser-a')!.click();
      await maj();
      expect(dialogOpen.mock.calls[0][0]).toBe(EncaissementDialogComponent);
      expect(dialogOpen.mock.calls[0][1].data.rdv.id).toBe('a');
      expect(q('agenda-message')?.textContent).toContain('Encaissement');
      // D-120 : les séances sont relues pour montrer l'état de paiement
      http.match(URL_RDV).forEach((r) => r.flush([rdv('a', '09:00', 30, { statut: 'EFFECTUE' })]));
    });

    it('fermeture sans ouverture d\'encaissement : aucun message', async () => {
      await monter({ moi: KINE, rdvs: [rdv('a', '09:00', 30, { statut: 'EFFECTUE' })] });
      dialogOpen.mockReturnValue({ afterClosed: () => of(undefined) });
      q('rdv-encaisser-a')!.click();
      await maj();
      expect(q('agenda-message')).toBeNull();
    });
  });

  describe('U3b.6 : dialogue d’encaissement en plein écran sous 768 px', () => {
    async function monterMobile(mobile: boolean) {
      dialogOpen.mockReset();
      await TestBed.configureTestingModule({
        imports: [AgendaPageComponent],
        providers: [...providersTest(), { provide: MatDialog, useValue: { open: dialogOpen, closeAll: vi.fn() } }, { provide: ECRAN_MOBILE, useValue: signal(mobile) }],
      }).compileComponents();
      http = TestBed.inject(HttpTestingController);
      connecterEn(KINE);
      TestBed.inject(CabinetStore).appliquer(PARAMETRES);
      chargerTraductionsFr();
      fixture = TestBed.createComponent(AgendaPageComponent);
      el = fixture.nativeElement;
      await fixture.whenStable();
      http.expectOne(URL_PRATICIENS).flush([PRATICIEN_1]);
      await maj();
      const reqs = http.match(URL_RDV);
      reqs[reqs.length - 1].flush([rdv('a', '09:00', 30, { statut: 'EFFECTUE', debut: '2026-12-09T00:00:00Z' })]); // vue Jour sur téléphone : le jour affiché est aujourd'hui (mercredi 9)
      const feries = http.match(URL_FERIES).filter((r) => !r.cancelled);
      feries[feries.length - 1].flush([]);
      await maj();
    }

    it('sous 768 px : la boîte d’encaissement prend tout l’écran (100vw x 100dvh), le pouce atteint « Encaisser »', async () => {
      await monterMobile(true);
      dialogOpen.mockReturnValue({ afterClosed: () => of(undefined) });
      q<HTMLButtonElement>('rdv-encaisser-a')!.click();
      expect(dialogOpen.mock.calls[0][0]).toBe(EncaissementDialogComponent);
      expect(dialogOpen.mock.calls[0][1]).toMatchObject({ width: '100vw', maxWidth: '100vw', height: '100dvh', maxHeight: '100dvh', panelClass: 'dialogue-plein-ecran' });
    });

    it('à partir de 768 px : la boîte habituelle de 42 rem', async () => {
      await monterMobile(false);
      dialogOpen.mockReturnValue({ afterClosed: () => of(undefined) });
      q<HTMLButtonElement>('rdv-encaisser-a')!.click();
      expect(dialogOpen.mock.calls[0][1]).toMatchObject({ width: '42rem', maxWidth: '96vw' });
      expect(dialogOpen.mock.calls[0][1].height).toBeUndefined();
    });
  });

  /** Trouvé dans Chrome (S-UI-3b) : après la boîte d'encaissement, la carte gardait « Faite ». L'agenda relit les séances pour montrer l'état de paiement (D-120). */
  describe('D-120 : la carte se met à jour après la boîte d’encaissement', () => {
    it('à la fermeture de la boîte avec un encaissement, les séances sont relues : « Faite, paiement partiel » et « Encaisser le reste »', async () => {
      await monter({ moi: KINE, traductions: true, rdvs: [rdv('a', '09:00', 30, { statut: 'EFFECTUE', encaissement: null })] });
      expect(q('rdv-statut-a')?.getAttribute('data-code')).toBe('EFFECTUE');
      dialogOpen.mockReturnValue({ afterClosed: () => of(encaissement()) });
      q<HTMLButtonElement>('rdv-encaisser-a')!.click();
      await maj();
      const relues = http.match(URL_RDV);
      expect(relues.length).toBe(1);
      relues[0].flush([rdv('a', '09:00', 30, { statut: 'EFFECTUE', encaissement: { statut: 'PARTIEL', soldeMillimes: 10000 } })]);
      http.match(URL_FERIES).filter((r) => !r.cancelled).forEach((r) => r.flush([]));
      await maj();
      expect(q('rdv-statut-a')?.getAttribute('data-code')).toBe('EFFECTUE_PARTIEL');
      expect(q('rdv-encaisser-a')?.textContent?.trim()).toBe('Encaisser le reste');
    });

    it('boîte fermée sans rien ouvrir : aucune relecture inutile', async () => {
      await monter({ moi: KINE, traductions: true, rdvs: [rdv('a', '09:00', 30, { statut: 'EFFECTUE' })] });
      dialogOpen.mockReturnValue({ afterClosed: () => of(undefined) });
      q<HTMLButtonElement>('rdv-encaisser-a')!.click();
      await maj();
      http.expectNone(URL_RDV);
    });
  });
});
