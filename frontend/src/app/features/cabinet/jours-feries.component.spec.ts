import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { afterEach } from 'vitest';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { aujourdhuiCabinet } from '../../core/i18n/dates-cabinet';
import { KINE, SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { PARAMETRES, URL_FERIES, URL_RDV, jourFerie, rdv } from '../../testing/agenda.fixtures';
import { JoursFeriesComponent } from './jours-feries.component';

const ANNEE = aujourdhuiCabinet(PARAMETRES.fuseau).slice(0, 4);
const J1 = `${ANNEE}-12-16`;
const J2 = `${ANNEE}-12-09`;
const LIGNES = '[data-testid^="jour-ferie-ligne-"]';

describe('JoursFeriesComponent (S3b-1 : liste, ajout, suppression)', () => {
  let fixture: ComponentFixture<JoursFeriesComponent>;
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
  const textes = () => Array.from(el.querySelectorAll(LIGNES)).map((l) => l.textContent ?? '');
  /** Remplit le formulaire et clique sur Ajouter, puis répond 201 au POST. */
  const ajouter = async (jour: string, libelle: string) => {
    await saisir('jours-feries-jour', jour);
    await saisir('jours-feries-libelle', libelle);
    await cliquer('jours-feries-ajouter');
  };
  const repondrePost = async (jour: string, libelle: string) => {
    http.expectOne((x) => x.method === 'POST').flush(jourFerie(jour, libelle), { status: 201, statusText: 'Created' });
    await maj();
  };

  async function monter(o: { moi?: typeof KINE; liste?: ReturnType<typeof jourFerie>[] } = {}) {
    await TestBed.configureTestingModule({ imports: [JoursFeriesComponent], providers: providersTest() }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    connecterEn(o.moi ?? KINE);
    TestBed.inject(CabinetStore).appliquer(PARAMETRES);
    chargerTraductionsFr();
    fixture = TestBed.createComponent(JoursFeriesComponent);
    el = fixture.nativeElement;
    await maj();
    const r = http.expectOne(URL_FERIES);
    expect(r.request.params.get('from')).toBe(`${ANNEE}-01-01`);
    expect(r.request.params.get('to')).toBe(`${ANNEE}-12-31`);
    r.flush(o.liste ?? []);
    await maj();
  }
  afterEach(() => http.verify());

  it('état vide : message, aide visible, aucune clé de traduction brute', async () => {
    await monter();
    expect(q('jours-feries-vide')).toBeTruthy();
    expect(q('jours-feries-aide')?.textContent).toContain('les séances déjà planifiées ne bougent pas');
    expect(el.textContent).not.toMatch(/\b(joursFeries|common|validation|error)\.[A-Za-z]/);
  });

  it('liste : libellé de chaque jour férié, dans l\'ordre reçu (trié par le serveur)', async () => {
    await monter({ liste: [jourFerie(J2, 'Alpha'), jourFerie(J1, 'Beta')] });
    const t = textes();
    expect(t.length).toBe(2);
    expect(t[0]).toContain('Alpha');
    expect(t[1]).toContain('Beta');
    expect(q('jours-feries-vide')).toBeNull();
  });

  it('année : changer d\'année recharge la liste de cette année', async () => {
    await monter();
    const sel = q<HTMLSelectElement>('jours-feries-annee')!;
    sel.value = String(Number(ANNEE) + 1);
    sel.dispatchEvent(new Event('change'));
    await maj();
    const r = http.expectOne(URL_FERIES);
    expect(r.request.params.get('from')).toBe(`${Number(ANNEE) + 1}-01-01`);
    r.flush([]);
  });

  it('ajout : date et libellé obligatoires (aucune requête tant que le formulaire est invalide)', async () => {
    await monter();
    await cliquer('jours-feries-ajouter');
    expect(q('jours-feries-jour-erreur')).toBeTruthy();
    expect(q('jours-feries-libelle-erreur')).toBeTruthy();
    http.expectNone((r) => r.method === 'POST');
  });

  it('libellé limité à 80 caractères (maxlength et validation)', async () => {
    await monter();
    expect(q<HTMLInputElement>('jours-feries-libelle')!.getAttribute('maxlength')).toBe('80');
    await ajouter(J1, 'x'.repeat(81));
    expect(q('jours-feries-libelle-erreur')).toBeTruthy();
    http.expectNone((r) => r.method === 'POST');
  });

  it('ajout : POST rogné, ligne insérée dans l\'ordre des dates, formulaire vidé, message ; 0 séance : aucun avertissement', async () => {
    await monter({ liste: [jourFerie(J2, 'Alpha')] });
    await ajouter(J1, '  Férié de test  ');
    const r = http.expectOne((x) => x.method === 'POST');
    expect(r.request.url).toBe('/api/v1/cabinet/jours-feries');
    expect(r.request.body).toEqual({ jour: J1, libelle: 'Férié de test' });
    r.flush(jourFerie(J1, 'Férié de test'), { status: 201, statusText: 'Created' });
    await maj();
    const lecture = http.expectOne(URL_RDV);
    expect(lecture.request.params.get('from')).toBe(J1);
    expect(lecture.request.params.get('to')).toBe(J1);
    lecture.flush([]);
    await maj();
    const t = textes();
    expect(t.length).toBe(2);
    expect(t[0]).toContain('Alpha'); // le 9 décembre avant le 16
    expect(t[1]).toContain('Férié de test');
    expect(q<HTMLInputElement>('jours-feries-libelle')!.value).toBe('');
    expect(q('jours-feries-message')).toBeTruthy();
    expect(q('jours-feries-avertissement')).toBeNull();
  });

  it('avertissement : N = 3 (ABSENT et ANNULE exclus), puis N = 1 au singulier', async () => {
    await monter();
    await ajouter(J1, 'Test');
    await repondrePost(J1, 'Test');
    http.expectOne(URL_RDV).flush([
      rdv('a', '09:00'), rdv('b', '10:00', 30, { statut: 'EFFECTUE' }), rdv('c', '11:00'), rdv('d', '12:00', 30, { statut: 'ABSENT' }), rdv('e', '13:00', 30, { statut: 'ANNULE' }),
    ]);
    await maj();
    expect(q('jours-feries-avertissement')?.textContent).toContain('3 séances déjà planifiées ce jour');
    expect(q('jours-feries-avertissement')?.textContent).toContain('ne sont pas modifiées');

    await ajouter(J2, 'Autre');
    await repondrePost(J2, 'Autre');
    http.expectOne(URL_RDV).flush([rdv('a', '09:00')]);
    await maj();
    expect(q('jours-feries-avertissement')?.textContent).toContain('1 séance déjà planifiée ce jour');
  });

  it('échec de la lecture de l\'agenda : le férié est ajouté quand même, sans avertissement ni erreur', async () => {
    await monter();
    await ajouter(J1, 'Test');
    await repondrePost(J1, 'Test');
    http.expectOne(URL_RDV).flush({ code: 'ACCES_REFUSE' }, { status: 403, statusText: 'KO' });
    await maj();
    expect(q('jours-feries-avertissement')).toBeNull();
    expect(q('jours-feries-erreur')).toBeNull();
    expect(el.querySelectorAll(LIGNES).length).toBe(1);
  });

  it('409 JOUR_FERIE_DEJA_EXISTANT : message traduit, la liste ne change pas', async () => {
    await monter({ liste: [jourFerie(J1, 'Alpha')] });
    await ajouter(J1, 'Beta');
    http.expectOne((x) => x.method === 'POST').flush({ status: 409, code: 'JOUR_FERIE_DEJA_EXISTANT' }, { status: 409, statusText: 'KO' });
    await maj();
    expect(q('jours-feries-erreur-ajout')?.textContent).toContain('déjà dans la liste');
    expect(q('jours-feries-erreur')).toBeNull();
    expect(el.querySelectorAll(LIGNES).length).toBe(1);
  });

  it('400 par champ : l\'erreur s\'affiche sous le champ concerné', async () => {
    await monter();
    await ajouter(J1, 'Test');
    http.expectOne((x) => x.method === 'POST').flush(
      { status: 400, code: 'VALIDATION_ERROR', errors: [{ field: 'jour', code: 'OUT_OF_RANGE' }] }, { status: 400, statusText: 'KO' });
    await maj();
    expect(q('jours-feries-jour-erreur')?.textContent).toContain('hors limites');
  });

  it('suppression avec confirmation : rien n\'est envoyé avant « Oui, supprimer » ; annuler referme sans requête', async () => {
    await monter({ liste: [jourFerie(J1, 'Alpha', 'id-a'), jourFerie(J2, 'Beta', 'id-b')] });
    await cliquer('jour-ferie-supprimer-id-a');
    expect(q('jour-ferie-confirmation-id-a')).toBeTruthy();
    http.expectNone((r) => r.method === 'DELETE');
    await cliquer('jour-ferie-annuler-id-a');
    expect(q('jour-ferie-confirmation-id-a')).toBeNull();
    await cliquer('jour-ferie-supprimer-id-a');
    await cliquer('jour-ferie-confirmer-id-a');
    const r = http.expectOne('/api/v1/cabinet/jours-feries/id-a');
    expect(r.request.method).toBe('DELETE');
    r.flush(null, { status: 204, statusText: 'No Content' });
    await maj();
    expect(el.querySelectorAll(LIGNES).length).toBe(1);
    expect(q('jours-feries-message')).toBeTruthy();
  });

  it("ajout d'un jour de l'année suivante : bascule sur cette année et recharge from=AAAA+1-01-01", async () => {
    await monter();
    const suivante = String(Number(ANNEE) + 1);
    await ajouter(`${suivante}-01-01`, 'Nouvel an');
    await repondrePost(`${suivante}-01-01`, 'Nouvel an');
    http.expectOne(URL_RDV).flush([]);
    const r = http.expectOne(URL_FERIES);
    expect(r.request.params.get('from')).toBe(`${suivante}-01-01`);
    expect(r.request.params.get('to')).toBe(`${suivante}-12-31`);
    r.flush([jourFerie(`${suivante}-01-01`, 'Nouvel an')]);
    await maj();
    expect(q<HTMLSelectElement>('jours-feries-annee')!.value).toBe(suivante);
    expect(textes()[0]).toContain('Nouvel an');
  });

  it('confirmation de suppression (a11y) : focus sur « Oui, supprimer », groupe nommé par la question', async () => {
    await monter({ liste: [jourFerie(J1, 'Alpha', 'id-a')] });
    await cliquer('jour-ferie-supprimer-id-a');
    expect(document.activeElement).toBe(q('jour-ferie-confirmer-id-a'));
    const groupe = q('jour-ferie-confirmation-id-a')!;
    expect(groupe.getAttribute('role')).toBe('group');
    const question = el.querySelector(`#${groupe.getAttribute('aria-labelledby')}`);
    expect(question?.textContent).toContain('Supprimer');
  });

  it('confirmation : après annulation puis après suppression, le focus revient au bouton Ajouter', async () => {
    await monter({ liste: [jourFerie(J1, 'Alpha', 'id-a')] });
    await cliquer('jour-ferie-supprimer-id-a');
    await cliquer('jour-ferie-annuler-id-a');
    expect(document.activeElement).toBe(q('jours-feries-ajouter'));
    await cliquer('jour-ferie-supprimer-id-a');
    (document.activeElement as HTMLElement).blur();
    await cliquer('jour-ferie-confirmer-id-a');
    http.expectOne('/api/v1/cabinet/jours-feries/id-a').flush(null, { status: 204, statusText: 'No Content' });
    await maj();
    expect(document.activeElement).toBe(q('jours-feries-ajouter'));
  });

  it('section : aria-labelledby statique et testids d\'erreur uniques', async () => {
    await monter();
    expect(q('jours-feries')!.getAttribute('aria-labelledby')).toBe('jours-feries-titre');
    expect(el.querySelectorAll('[data-testid="jours-feries-erreur"]').length).toBeLessThanOrEqual(1);
  });

  it('suppression : 404 => message d\'erreur traduit', async () => {
    await monter({ liste: [jourFerie(J1, 'Alpha', 'id-a')] });
    await cliquer('jour-ferie-supprimer-id-a');
    await cliquer('jour-ferie-confirmer-id-a');
    http.expectOne('/api/v1/cabinet/jours-feries/id-a').flush({ status: 404, code: 'RESSOURCE_INTROUVABLE' }, { status: 404, statusText: 'KO' });
    await maj();
    expect(q('jours-feries-erreur-ajout')?.textContent).toContain('introuvable');
  });

  it('sans CABINET_PARAMETRER : liste visible mais ni formulaire ni bouton de suppression', async () => {
    await monter({ moi: SECRETAIRE, liste: [jourFerie(J1, 'Alpha', 'id-a')] });
    expect(q('jour-ferie-ligne-id-a')).toBeTruthy();
    expect(q('jours-feries-form')).toBeNull();
    expect(q('jour-ferie-supprimer-id-a')).toBeNull();
  });

  it('échec du chargement de la liste : message d\'erreur et bouton Réessayer', async () => {
    await TestBed.configureTestingModule({ imports: [JoursFeriesComponent], providers: providersTest() }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    connecterEn(KINE);
    TestBed.inject(CabinetStore).appliquer(PARAMETRES);
    chargerTraductionsFr();
    fixture = TestBed.createComponent(JoursFeriesComponent);
    el = fixture.nativeElement;
    await maj();
    http.expectOne(URL_FERIES).flush({}, { status: 500, statusText: 'KO' });
    await maj();
    expect(q('jours-feries-erreur')).toBeTruthy();
    await cliquer('jours-feries-reessayer');
    http.expectOne(URL_FERIES).flush([]);
  });
});
