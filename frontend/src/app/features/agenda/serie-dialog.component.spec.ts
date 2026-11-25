import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { afterEach, vi } from 'vitest';
import { Occurrence, SimulationSerie } from '../../core/api/agenda.models';
import { PraticiensService } from '../../core/api/praticiens.service';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { ID_PRATICIEN_1, ID_PRATICIEN_2, PRATICIEN_1, PRATICIEN_2 } from '../../testing/agenda.fixtures';
import { KINE, SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { ID_P1, ID_P2, resume } from '../../testing/patients.fixtures';
import { ID_PEC, ID_PEC_2, page, resumePec } from '../../testing/pec.fixtures';
import { SerieDialogComponent, SerieDialogData } from './serie-dialog.component';

const URL_SIM = '/api/v1/series/simulation';
const URL_SERIE = '/api/v1/series';
const occ = (jour: string, conflit = false): Occurrence => ({ debut: `${jour}T08:00:00Z`, fin: `${jour}T08:45:00Z`, conflit });
const simulation = (conflits: number[] = [], n = 3): SimulationSerie => ({
  praticien: PRATICIEN_1, dureeMinutes: 45, nombreConflits: conflits.length, joursFeriesSautes: [],
  occurrences: ['2026-12-07', '2026-12-09', '2026-12-11', '2026-12-14'].slice(0, n).map((j, i) => occ(j, conflits.includes(i))),
});

describe('SerieDialogComponent (S3-1, S3-2, S3-11, S3-12, S3-16)', () => {
  const close = vi.fn();
  let fixture: ComponentFixture<SerieDialogComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };
  const saisir = async (id: string, valeur: string) => {
    const i = q<HTMLInputElement>(id)!;
    i.value = valeur;
    i.dispatchEvent(new Event('input'));
    await maj();
  };
  const cliquer = async (id: string) => {
    q(id)!.click();
    await maj();
  };

  async function monter(o: { data?: SerieDialogData; defautCabinet?: number; praticiens?: typeof PRATICIEN_1[]; moi?: typeof KINE; traductions?: boolean; cabinetNonCharge?: boolean; pecs?: unknown[] } = {}) {
    close.mockClear();
    await TestBed.configureTestingModule({
      imports: [SerieDialogComponent],
      providers: [...providersTest(), { provide: MAT_DIALOG_DATA, useValue: o.data ?? { patient: resume({ id: ID_P1 }) } }, { provide: MatDialogRef, useValue: { close } }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    connecterEn(o.moi ?? SECRETAIRE);
    if (!o.cabinetNonCharge) TestBed.inject(CabinetStore).appliquer({ fuseau: 'Africa/Tunis', dureeSeanceDefautMinutes: o.defautCabinet ?? 30 });
    const pr = TestBed.inject(PraticiensService);
    pr.liste.set(o.praticiens ?? [PRATICIEN_1]);
    pr.charge.set(true);
    if (o.traductions) chargerTraductionsFr();
    fixture = TestBed.createComponent(SerieDialogComponent);
    el = fixture.nativeElement;
    await maj();
    // S4 : les PEC du patient choisi se chargent (liste facultative « PEC » du dialogue).
    http.match((r) => r.url === '/api/v1/pec').forEach((r) => r.flush(page(o.pecs ?? [])));
    await maj();
  }
  /** Formulaire valide : lundi et mercredi, 10 séances (défaut), durée du cabinet. */
  const remplir = async () => {
    await cliquer('serie-jour-MONDAY');
    await cliquer('serie-jour-WEDNESDAY');
    await saisir('serie-date', '2026-12-07');
  };
  afterEach(() => http.verify());

  it('S4 : PEC du patient proposée (facultative), « Aucune PEC » par défaut même avec une seule PEC ; le choix part dans la création', async () => {
    await monter({ pecs: [resumePec(), resumePec({ id: ID_PEC_2, code: '13/2026/0002', statutCycle: 'DEPOSEE' })], traductions: true });
    const sel = q<HTMLSelectElement>('serie-pec')!;
    expect(sel.value).toBe('');
    expect(Array.from(sel.options).map((o) => o.value)).toEqual(['', ID_PEC]);
    await remplir();
    sel.value = ID_PEC;
    sel.dispatchEvent(new Event('change'));
    await maj();
    await cliquer('serie-verifier');
    http.expectOne(URL_SIM).flush(simulation());
    await maj();
    await cliquer('serie-creer');
    const r = http.expectOne(URL_SERIE);
    expect(r.request.body.pecId).toBe(ID_PEC);
    r.flush({ serieId: 's', dureeMinutes: 30, rendezVous: [], datesSautees: [] });
  });

  it('S4 : sans choix de PEC, aucun pecId n’est envoyé ; patient sans PEC : aucun sélecteur', async () => {
    await monter({ pecs: [resumePec()] });
    await remplir();
    await cliquer('serie-verifier');
    http.expectOne(URL_SIM).flush(simulation());
    await maj();
    await cliquer('serie-creer');
    const r = http.expectOne(URL_SERIE);
    expect('pecId' in r.request.body).toBe(false);
    r.flush({ serieId: 's', dureeMinutes: 30, rendezVous: [], datesSautees: [] });
    TestBed.resetTestingModule();
    await monter({ pecs: [] });
    expect(q('serie-pec')).toBeNull();
  });

  it('S4 : 409 PEC_VERROUILLEE à la création : message traduit', async () => {
    await monter({ pecs: [resumePec()], traductions: true });
    await remplir();
    await cliquer('serie-verifier');
    http.expectOne(URL_SIM).flush(simulation());
    await maj();
    await cliquer('serie-creer');
    http.expectOne(URL_SERIE).flush({ status: 409, code: 'PEC_VERROUILLEE' }, { status: 409, statusText: 'KO' });
    await maj();
    expect(q('serie-erreur')?.textContent).toContain('déposée ou remboursée');
  });

  it('S3-11 : la durée est préremplie avec la durée par défaut du cabinet (30, puis 45) et modifiable', async () => {
    await monter({ defautCabinet: 45 });
    expect(q<HTMLInputElement>('serie-duree')!.value).toBe('45');
    expect(q('serie-duree-aide')?.textContent).toContain('serie.dureeAide');
    await saisir('serie-duree', '60');
    expect(q<HTMLInputElement>('serie-duree')!.value).toBe('60');
  });

  it('M-3 : store chargé en retard => durée mise à jour tant que le champ est intact ; une saisie de l\'utilisateur est conservée', async () => {
    await monter({ cabinetNonCharge: true });
    expect(q<HTMLInputElement>('serie-duree')!.value).toBe('30'); // valeur initiale du store, pas encore chargé
    http.expectOne('/api/v1/cabinet/parametres').flush({ fuseau: 'Africa/Tunis', dureeSeanceDefautMinutes: 50 });
    await maj();
    expect(q<HTMLInputElement>('serie-duree')!.value).toBe('50');
    await saisir('serie-duree', '60');
    TestBed.inject(CabinetStore).appliquer({ fuseau: 'Africa/Tunis', dureeSeanceDefautMinutes: 40 });
    await maj();
    expect(q<HTMLInputElement>('serie-duree')!.value).toBe('60');
  });

  it('M-2 : plusieurs praticiens, secrétaire : option vide « Choisir », champ obligatoire, aucune simulation sans choix', async () => {
    await monter({ praticiens: [PRATICIEN_1, PRATICIEN_2], traductions: true });
    await remplir();
    const select = q<HTMLSelectElement>('serie-praticien')!;
    expect(select.value).toBe('');
    expect(select.options[0].textContent).toContain('Choisir');
    await cliquer('serie-verifier');
    http.expectNone(URL_SIM);
    expect(q('serie-praticienId-erreur')).toBeTruthy();
    select.value = ID_PRATICIEN_1;
    select.dispatchEvent(new Event('change'));
    await cliquer('serie-verifier');
    expect(http.expectOne(URL_SIM).request.body.praticienId).toBe(ID_PRATICIEN_1);
  });

  it('M-2 : un seul praticien, secrétaire : aucun sélecteur et simulation possible sans choix', async () => {
    await monter({ moi: SECRETAIRE });
    await remplir();
    expect(q('serie-praticien')).toBeNull();
    await cliquer('serie-verifier');
    http.expectOne(URL_SIM).flush(simulation([], 3));
  });

  it('valeurs initiales : 10 séances, 09:00, patient présélectionné sans champ de recherche', async () => {
    await monter();
    expect(q<HTMLInputElement>('serie-nombre')!.value).toBe('10');
    expect(q<HTMLInputElement>('serie-heure')!.value).toBe('09:00');
    expect(q('serie-patient-choisi')?.textContent).toContain('Amel Fictif');
    expect(q('serie-patient-recherche')).toBeNull();
  });

  it('S3-16 : durée hors bornes (0, 4, 481) refusée par champ, sans appel serveur', async () => {
    await monter();
    await remplir();
    for (const d of ['0', '4', '481']) {
      await saisir('serie-duree', d);
      await cliquer('serie-verifier');
      expect(q('serie-dureeMinutes-erreur')?.textContent, d).toContain('validation.OUT_OF_RANGE');
      http.expectNone(URL_SIM);
    }
    await saisir('serie-duree', '5');
    expect(q('serie-dureeMinutes-erreur')).toBeNull();
    await saisir('serie-duree', '480');
    expect(q('serie-dureeMinutes-erreur')).toBeNull();
  });

  it('nombre de séances : 1 à 30 (0 et 31 refusés, 1 et 30 acceptés)', async () => {
    await monter();
    await remplir();
    for (const n of ['0', '31']) {
      await saisir('serie-nombre', n);
      await cliquer('serie-verifier');
      expect(q('serie-nombre-erreur')?.textContent, n).toContain('validation.OUT_OF_RANGE');
      http.expectNone(URL_SIM);
    }
    await saisir('serie-nombre', '1');
    await cliquer('serie-verifier');
    http.expectOne(URL_SIM).flush(simulation([], 1));
    await maj();
    expect(q('serie-simulation')).toBeTruthy();
    await cliquer('serie-ajuster');
    await saisir('serie-nombre', '30');
    await cliquer('serie-verifier');
    expect(http.expectOne(URL_SIM).request.body.nombre).toBe(30);
  });

  it('patient et jours obligatoires : messages et aucun appel', async () => {
    await monter({ data: {} });
    await cliquer('serie-verifier');
    expect(q('serie-patient-erreur')).toBeTruthy();
    expect(q('serie-jours-erreur')).toBeTruthy();
    http.expectNone(URL_SIM);
  });

  it('vérifier : POST /series/simulation (heure locale, durée explicite), rien n\'est créé ; aucun conflit => « Créer la série »', async () => {
    await monter({ defautCabinet: 45 });
    await remplir();
    await cliquer('serie-verifier');
    const r = http.expectOne(URL_SIM);
    expect(r.request.body).toEqual({
      patientId: ID_P1, nombre: 10, joursSemaine: ['MONDAY', 'WEDNESDAY'], heureDebut: '09:00', dureeMinutes: 45, dateDebut: '2026-12-07',
    });
    r.flush(simulation([], 3));
    await maj();
    http.expectNone(URL_SERIE); // rien créé avant « Créer »
    expect(q('serie-aucun-conflit')).toBeTruthy();
    expect(q('serie-creer')).toBeTruthy();
    expect(q('serie-creer-sauter')).toBeNull();
    expect(el.querySelectorAll('[data-testid^="serie-occurrence-"]').length).toBe(3);
    expect(q('serie-occurrence-0')?.textContent).toContain('09:00 - 09:45');
  });

  it('S3-2 : conflits en évidence ; « Créer en sautant les conflits » envoie surConflit SAUTER et ferme avec la série', async () => {
    await monter();
    await remplir();
    await cliquer('serie-verifier');
    http.expectOne(URL_SIM).flush(simulation([1], 3));
    await maj();
    expect(q('serie-conflit-1')).toBeTruthy();
    expect(q('serie-occurrence-1')?.classList.contains('conflit')).toBe(true);
    expect(q('serie-libre-0')).toBeTruthy();
    expect(q('serie-nombre-conflits')).toBeTruthy();
    expect(q('serie-creer')).toBeNull();
    http.expectNone(URL_SERIE);
    await cliquer('serie-creer-sauter');
    const r = http.expectOne(URL_SERIE);
    expect(r.request.method).toBe('POST');
    expect(r.request.body.surConflit).toBe('SAUTER');
    const creee = { serieId: 's', dureeMinutes: 45, rendezVous: [], datesSautees: [occ('2026-12-09', true)] };
    r.flush(creee, { status: 201, statusText: 'Created' });
    expect(close).toHaveBeenCalledWith(creee);
  });

  it('sans conflit : « Créer la série » envoie surConflit REFUSER', async () => {
    await monter();
    await remplir();
    await cliquer('serie-verifier');
    http.expectOne(URL_SIM).flush(simulation([], 3));
    await maj();
    await cliquer('serie-creer');
    const r = http.expectOne(URL_SERIE);
    expect(r.request.body.surConflit).toBe('REFUSER');
    r.flush({ serieId: 's', dureeMinutes: 45, rendezVous: [] }, { status: 201, statusText: 'Created' });
    expect(close).toHaveBeenCalled();
  });

  it('toutes les dates en conflit : « sauter » est désactivé (rien à créer)', async () => {
    await monter();
    await remplir();
    await cliquer('serie-verifier');
    http.expectOne(URL_SIM).flush(simulation([0, 1], 2));
    await maj();
    expect(q<HTMLButtonElement>('serie-creer-sauter')!.disabled).toBe(true);
  });

  it('course : 409 CRENEAU_OCCUPE à la création => retour à la simulation avec le conflit marqué et le message d\'erreur', async () => {
    await monter();
    await remplir();
    await cliquer('serie-verifier');
    http.expectOne(URL_SIM).flush(simulation([], 3));
    await maj();
    await cliquer('serie-creer');
    http.expectOne(URL_SERIE).flush(
      { status: 409, code: 'CRENEAU_OCCUPE', conflits: [occ('2026-12-11', true)] }, { status: 409, statusText: 'Conflict' },
    );
    await maj();
    expect(close).not.toHaveBeenCalled();
    expect(q('serie-conflit-2')).toBeTruthy();
    // U3a.10 : le bloc d'erreur porte un data-code stable (le texte vient du catalogue de déblocage)
    expect(q('serie-erreur')?.getAttribute('data-code')).toBe('CRENEAU_OCCUPE');
    expect(q('serie-creer-sauter')).toBeTruthy();
  });

  it('« Ajuster » revient à la saisie en gardant les valeurs', async () => {
    await monter();
    await remplir();
    await saisir('serie-duree', '50');
    await cliquer('serie-verifier');
    http.expectOne(URL_SIM).flush(simulation([0], 3));
    await maj();
    await cliquer('serie-ajuster');
    expect(q('serie-saisie')).toBeTruthy();
    expect(q<HTMLInputElement>('serie-duree')!.value).toBe('50');
    expect(q<HTMLInputElement>('serie-jour-MONDAY')!.checked).toBe(true);
    expect(q<HTMLInputElement>('serie-date')!.value).toBe('2026-12-07');
  });

  it('400 OUT_OF_RANGE du serveur sur dureeMinutes : reporté sur le champ, retour à la saisie', async () => {
    await monter();
    await remplir();
    await cliquer('serie-verifier');
    http.expectOne(URL_SIM).flush(
      { status: 400, code: 'VALIDATION_ERROR', errors: [{ field: 'dureeMinutes', code: 'OUT_OF_RANGE', params: {} }] }, { status: 400, statusText: 'Bad' },
    );
    await maj();
    expect(q('serie-saisie')).toBeTruthy();
    expect(q('serie-dureeMinutes-erreur')?.textContent).toContain('validation.OUT_OF_RANGE');
  });

  it('un seul praticien : aucun sélecteur et aucun praticienId envoyé', async () => {
    await monter();
    await remplir();
    expect(q('serie-praticien')).toBeNull();
    await cliquer('serie-verifier');
    const r = http.expectOne(URL_SIM);
    expect('praticienId' in r.request.body).toBe(false);
    r.flush(simulation([], 3));
  });

  it('plusieurs praticiens : sélecteur, défaut = le kiné connecté, praticienId envoyé ; PRATICIEN_INVALIDE du serveur affiché', async () => {
    await monter({ praticiens: [PRATICIEN_1, PRATICIEN_2], moi: { ...KINE, id: ID_PRATICIEN_2 } });
    await remplir();
    const select = q<HTMLSelectElement>('serie-praticien')!;
    expect(select).toBeTruthy();
    expect(select.value).toBe(ID_PRATICIEN_2);
    select.value = ID_PRATICIEN_1;
    select.dispatchEvent(new Event('change'));
    await cliquer('serie-verifier');
    const r = http.expectOne(URL_SIM);
    expect(r.request.body.praticienId).toBe(ID_PRATICIEN_1);
    r.flush({ status: 400, code: 'VALIDATION_ERROR', errors: [{ field: 'praticienId', code: 'PRATICIEN_INVALIDE', params: {} }] }, { status: 400, statusText: 'Bad' });
    await maj();
    expect(q('serie-praticienId-erreur')?.textContent).toContain('validation.PRATICIEN_INVALIDE');
  });

  it('recherche d\'un patient (PatientsStore) puis choix ; « changer » rouvre la recherche', async () => {
    await monter({ data: {} });
    vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] });
    const champ = q<HTMLInputElement>('serie-patient-recherche')!;
    champ.value = 'imag';
    champ.dispatchEvent(new Event('input'));
    vi.advanceTimersByTime(400);
    vi.useRealTimers();
    const r = http.expectOne((x) => x.url === '/api/v1/patients');
    expect(r.request.params.get('q')).toBe('imag');
    r.flush({ content: [resume({ id: ID_P2, nom: 'Imaginaire', prenom: 'Sami' })], page: 0, size: 10, totalElements: 1 });
    await maj();
    await cliquer(`serie-patient-option-${ID_P2}`);
    http.expectOne((x) => x.url === '/api/v1/pec').flush(page([]));
    expect(q('serie-patient-choisi')?.textContent).toContain('Sami Imaginaire');
    await cliquer('serie-patient-changer');
    expect(q('serie-patient-recherche')).toBeTruthy();
  });

  describe('S3b-2 : jours fériés du cabinet', () => {
    const case_ = () => q<HTMLInputElement>('serie-sauter-feries')!;
    const avecFeries = (n = 3): SimulationSerie => ({ ...simulation([], n), joursFeriesSautes: [{ jour: '2026-12-09', libelle: 'Férié de test' }] });

    it('la case « Sauter les jours fériés du cabinet » est cochée par défaut et décochable', async () => {
      await monter({ traductions: true });
      expect(case_().checked).toBe(true);
      expect(q('serie-sauter-feries-libelle')?.textContent).toContain('Sauter les jours fériés du cabinet');
      case_().click();
      await maj();
      expect(case_().checked).toBe(false);
    });

    it('cochée (défaut) : le champ n\'est pas envoyé (le serveur applique vrai) ; décochée : sauterJoursFeries false dans la simulation ET la création', async () => {
      await monter();
      await remplir();
      await cliquer('serie-verifier');
      const r1 = http.expectOne(URL_SIM);
      expect('sauterJoursFeries' in r1.request.body).toBe(false);
      r1.flush(simulation());
      await maj();
      await cliquer('serie-ajuster');
      case_().click();
      await maj();
      await cliquer('serie-verifier');
      const r2 = http.expectOne(URL_SIM);
      expect(r2.request.body.sauterJoursFeries).toBe(false);
      r2.flush(simulation());
      await maj();
      await cliquer('serie-creer');
      const r3 = http.expectOne(URL_SERIE);
      expect(r3.request.body.sauterJoursFeries).toBe(false);
      r3.flush({ serieId: 's', dureeMinutes: 30, rendezVous: [], datesSautees: [], joursFeriesSautes: [] });
    });

    it('simulation : jours fériés sautés listés (date et libellé) à part des conflits ; le décompte reste celui de la série', async () => {
      await monter({ traductions: true });
      await remplir();
      await cliquer('serie-verifier');
      http.expectOne(URL_SIM).flush(avecFeries(3));
      await maj();
      const liste = q('serie-feries-sautes')!;
      expect(liste).toBeTruthy();
      expect(liste.textContent).toContain('Férié de test');
      expect(liste.textContent).toContain('9');
      expect(q('serie-ferie-saute-2026-12-09')).toBeTruthy();
      expect(q('serie-resume')?.textContent).toContain('3 séance(s) de 45 min');
      expect(q('serie-aucun-conflit')).toBeTruthy(); // un férié n'est pas un conflit
      expect(q('serie-nombre-conflits')).toBeNull();
      expect(el.querySelectorAll('[data-testid^="serie-conflit-"]').length).toBe(0);
      expect(el.textContent).not.toMatch(/\b(serie|agenda|common)\.[A-Za-z]/);
    });

    it('simulation sans jour férié sauté : aucune liste', async () => {
      await monter();
      await remplir();
      await cliquer('serie-verifier');
      http.expectOne(URL_SIM).flush(simulation());
      await maj();
      expect(q('serie-feries-sautes')).toBeNull();
    });

    it('création : jamais appelée avant « Créer » malgré les fériés ; la série créée est renvoyée à l\'appelant', async () => {
      await monter();
      await remplir();
      await cliquer('serie-verifier');
      http.expectOne(URL_SIM).flush(avecFeries());
      await maj();
      http.expectNone(URL_SERIE);
      await cliquer('serie-creer');
      const creee = { serieId: 's', dureeMinutes: 45, rendezVous: [], datesSautees: [], joursFeriesSautes: [{ jour: '2026-12-09', libelle: 'Férié de test' }] };
      http.expectOne(URL_SERIE).flush(creee);
      expect(close).toHaveBeenCalledWith(creee);
    });

    it('400 TROP_DE_JOURS_FERIES : message dédié, retour à la saisie possible', async () => {
      await monter({ traductions: true });
      await remplir();
      await cliquer('serie-verifier');
      http.expectOne(URL_SIM).flush(
        { status: 400, code: 'VALIDATION_ERROR', errors: [{ field: 'joursSemaine', code: 'TROP_DE_JOURS_FERIES' }] }, { status: 400, statusText: 'KO' });
      await maj();
      expect(q('serie-erreur')?.textContent).toContain('Trop de jours fériés');
      expect(q('serie-saisie')).toBeTruthy();
    });
  });

  it('annuler : aucune requête', async () => {
    await monter();
    await cliquer('serie-annuler');
    http.expectNone(URL_SIM);
    http.expectNone(URL_SERIE);
  });

  it('textes traduits : aucune clé brute à l\'écran, noms de jours selon la langue', async () => {
    await monter({ traductions: true });
    await remplir();
    expect(el.textContent).not.toMatch(/\b(serie|agenda|praticien|common|validation)\.[A-Za-z]/);
    expect(q('serie-titre')?.textContent).toContain('Nouvelle série de séances');
    expect(el.textContent?.toLowerCase()).toContain('lundi');
    await cliquer('serie-verifier');
    http.expectOne(URL_SIM).flush(simulation([1], 3));
    await maj();
    expect(el.textContent).not.toMatch(/\b(serie|agenda|praticien|common|validation)\.[A-Za-z]/);
    expect(q('serie-conflit-1')?.textContent).toContain('Créneau occupé');
  });
});
