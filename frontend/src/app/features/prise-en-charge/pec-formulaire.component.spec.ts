import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { afterEach, vi } from 'vitest';
import { PraticienResume } from '../../core/api/agenda.models';
import { Pec, PecPreSaisie } from '../../core/api/pec.models';
import { PRATICIEN_1, PRATICIEN_2 } from '../../testing/agenda.fixtures';
import { KINE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { ID_P1 } from '../../testing/patients.fixtures';
import { CENTRES, ID_PEC, URL_CENTRES, pec, preSaisie } from '../../testing/pec.fixtures';
import { PecFormulaireComponent } from './pec-formulaire.component';

describe('PecFormulaireComponent', () => {
  let fixture: ComponentFixture<PecFormulaireComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  let navigate: ReturnType<typeof vi.fn>;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
    await fixture.whenStable();
  };
  const saisir = async (id: string, valeur: string) => {
    const i = q<HTMLInputElement | HTMLSelectElement>(id)!;
    i.value = valeur;
    i.dispatchEvent(new Event(i.tagName === 'SELECT' ? 'change' : 'input'));
    await maj();
  };

  async function monter(o: { pre?: PecPreSaisie; existante?: Pec; praticiens?: PraticienResume[] } = {}) {
    await TestBed.configureTestingModule({ imports: [PecFormulaireComponent], providers: providersTest() }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true) as unknown as ReturnType<typeof vi.fn>;
    connecterEn(KINE);
    chargerTraductionsFr();
    fixture = TestBed.createComponent(PecFormulaireComponent);
    if (o.existante) {
      fixture.componentRef.setInput('mode', 'modification');
      fixture.componentRef.setInput('id', ID_PEC);
    } else {
      fixture.componentRef.setInput('id', ID_P1);
    }
    el = fixture.nativeElement;
    await maj();
    if (o.existante) http.expectOne(`/api/v1/pec/${ID_PEC}`).flush(o.existante);
    else http.expectOne((r) => r.url === '/api/v1/pec/pre-saisie').flush(o.pre ?? preSaisie());
    http.expectOne('/api/v1/praticiens').flush(o.praticiens ?? [PRATICIEN_1]);
    await maj();
    http.expectOne(URL_CENTRES).flush(CENTRES);
    await maj();
  }
  afterEach(() => http.verify());

  const remplirMinimum = async () => {
    await saisir('bureau-cnam-input', '13');
    await saisir('pec-numeroOrdre', '1');
    await saisir('pec-nbPrescrites', '10');
  };

  it('S4-10 : pré-saisie depuis la fiche (racine, clé, qualité suggérée), modifiable ; le patient est affiché', async () => {
    await monter();
    expect(q<HTMLInputElement>('pec-affiliationRacine')!.value).toBe('99000001');
    expect(q<HTMLInputElement>('pec-affiliationCle')!.value).toBe('12');
    expect(q<HTMLSelectElement>('pec-qualite')!.value).toBe('ASSURE');
    expect(q('pec-form-patient')?.textContent).toContain('Amel Fictif');
    await saisir('pec-affiliationRacine', '99000002');
    expect(q<HTMLInputElement>('pec-affiliationRacine')!.value).toBe('99000002');
    expect(/^\d{4}$/.test(q<HTMLInputElement>('pec-annee')!.value)).toBe(true);
  });

  it('S4-20 : ayant droit ou patient hors CNAM : aucune qualité suggérée, champs vides ; la qualité propose 3 valeurs et reste facultative', async () => {
    await monter({ pre: preSaisie({ typeAssure: 'AYANT_DROIT', qualiteSuggeree: null, affiliationRacine: null, affiliationCle: null }) });
    expect(q<HTMLSelectElement>('pec-qualite')!.value).toBe('');
    expect(q<HTMLInputElement>('pec-affiliationRacine')!.value).toBe('');
    const valeurs = Array.from(q('pec-qualite')!.querySelectorAll('option')).map((o) => (o as HTMLOptionElement).value);
    expect(valeurs).toEqual(['', 'ASSURE', 'CONJOINT', 'AUTRE']);
    await remplirMinimum();
    q('pec-enregistrer')!.click();
    const r = http.expectOne('/api/v1/pec');
    expect(r.request.body.qualite ?? null).toBeNull();
    r.flush(pec(), { status: 201, statusText: 'Created' });
  });

  it('S4-13 : bandeau « consentement non recueilli » non bloquant (la création reste possible)', async () => {
    await monter({ pre: preSaisie({ patient: { id: ID_P1, nom: 'Fictif', prenom: 'Amel', consentementRecueilli: false } }) });
    expect(q('pec-bandeau-consentement')?.textContent).toContain('Consentement non recueilli');
    expect(q('pec-bandeau-consentement-lien')?.getAttribute('href')).toBe(`/patients/${ID_P1}`);
    await remplirMinimum();
    q('pec-enregistrer')!.click();
    http.expectOne('/api/v1/pec').flush(pec(), { status: 201, statusText: 'Created' });
  });

  it('création : envoie le corps du contrat (tarif en DT converti en millimes, responsable absent avec un seul praticien) puis ouvre la PEC', async () => {
    await monter();
    expect(q('pec-responsableId')).toBeNull();
    await remplirMinimum();
    await saisir('pec-tarif', '11.5');
    await saisir('pec-frequence', '3');
    q('pec-enregistrer')!.click();
    const r = http.expectOne('/api/v1/pec');
    expect(r.request.method).toBe('POST');
    expect(r.request.body).toMatchObject({
      patientId: ID_P1, bureauCnam: '13', numeroOrdre: 1, nbPrescrites: 10, tarifCnamMillimes: 11500, frequenceParSemaine: 3,
      affiliationRacine: '99000001', affiliationCle: '12', qualite: 'ASSURE',
    });
    expect('responsableId' in r.request.body).toBe(false);
    r.flush(pec({ id: 'nouvelle' }), { status: 201, statusText: 'Created' });
    expect(navigate).toHaveBeenCalledWith(['/pec', 'nouvelle']);
  });

  it('S4-18 : un bureau hors liste (99) n’empêche pas l’enregistrement ; avertissement non bloquant affiché', async () => {
    await monter();
    await saisir('bureau-cnam-input', '99');
    await saisir('pec-numeroOrdre', '1');
    await saisir('pec-nbPrescrites', '10');
    expect(q('bureau-cnam-avertissement')).toBeTruthy();
    q('pec-enregistrer')!.click();
    const r = http.expectOne('/api/v1/pec');
    expect(r.request.body.bureauCnam).toBe('99');
    r.flush(pec({ bureauCnam: '99', bureauCnamNom: null, avertissements: ['BUREAU_CNAM_INCONNU'] }), { status: 201, statusText: 'Created' });
  });

  it('champs invalides : message par champ, aucun appel', async () => {
    await monter();
    await saisir('pec-numeroOrdre', '0');
    await saisir('pec-nbPrescrites', '201');
    q('pec-enregistrer')!.click();
    await maj();
    expect(q('pec-bureauCnam-erreur')).toBeTruthy();
    expect(q('pec-numeroOrdre-erreur')).toBeTruthy();
    expect(q('pec-nbPrescrites-erreur')).toBeTruthy();
    http.expectNone('/api/v1/pec');
  });

  it('S4-11 (correction testeur, capture 04) : CODE_PEC_DEJA_UTILISE affiché UNE SEULE FOIS, au niveau du code, lisible et annoncé (role alert)', async () => {
    await monter();
    await remplirMinimum();
    q('pec-enregistrer')!.click();
    http.expectOne('/api/v1/pec').flush({ status: 409, code: 'CODE_PEC_DEJA_UTILISE' }, { status: 409, statusText: 'KO' });
    await maj();
    expect(q('pec-code-erreur')?.textContent).toContain('existe déjà');
    expect(q('pec-code-erreur')?.getAttribute('role')).toBe('alert');
    expect(el.textContent!.split('existe déjà').length - 1).toBe(1);
    for (const c of ['bureauCnam', 'annee', 'numeroOrdre']) expect(q(`pec-${c}-erreur`), c).toBeNull();
  });

  it('S4-11 (BUG-1) : le message du code en double disparaît dès qu’un des trois champs change, et le 2e clic émet un 2e POST', async () => {
    await monter();
    await remplirMinimum();
    q('pec-enregistrer')!.click();
    http.expectOne('/api/v1/pec').flush({ status: 409, code: 'CODE_PEC_DEJA_UTILISE' }, { status: 409, statusText: 'KO' });
    await maj();
    expect(q('pec-code-erreur')).toBeTruthy();
    await saisir('pec-numeroOrdre', '2');
    expect(q('pec-code-erreur')).toBeNull();
    q('pec-enregistrer')!.click();
    const r = http.expectOne('/api/v1/pec');
    expect(r.request.body.numeroOrdre).toBe(2);
    r.flush(pec(), { status: 201, statusText: 'Created' });
  });

  it('correction testeur (capture 04) : l’aide du bureau et les aides de champ ne sont plus à hauteur fixe (ne chevauchent plus le message suivant)', async () => {
    await monter();
    const champs = Array.from(el.querySelectorAll('mat-form-field'));
    expect(champs.length).toBeGreaterThan(5);
    for (const c of champs) expect(c.querySelector('.mat-mdc-form-field-subscript-dynamic-size'), c.textContent ?? '').toBeTruthy();
  });

  it('COSM-1 : les lignes de champs sont alignées en haut (pas étirées à la case voisine) et espacées verticalement', async () => {
    await monter();
    const ligne = getComputedStyle(el.querySelector('.ligne')!);
    expect(ligne.alignItems).toMatch(/start/);
    expect(ligne.marginBlockEnd || ligne.marginBottom).not.toMatch(/^(0|0px|)$/);
    const large = getComputedStyle(el.querySelector('mat-form-field.large')!);
    expect(large.marginBlockEnd || large.marginBottom).not.toMatch(/^(0|0px|)$/);
  });

  it('modification : un champ facultatif vidé est envoyé à null (remplacement complet)', async () => {
    await monter({ existante: pec({ version: 4 }) });
    await saisir('pec-tarif', '');
    await saisir('pec-reference', '');
    q('pec-enregistrer')!.click();
    const r = http.expectOne(`/api/v1/pec/${ID_PEC}`);
    expect(r.request.body.tarifCnamMillimes).toBeNull();
    expect(r.request.body.referenceOrdonnance).toBeNull();
    expect(r.request.body).toMatchObject({ bureauCnam: '13', nbPrescrites: 10, version: 4 });
    r.flush(pec());
  });

  it('400 par champ : reporté sur le bon champ (tarifCnamMillimes sur le tarif)', async () => {
    await monter();
    await remplirMinimum();
    q('pec-enregistrer')!.click();
    http.expectOne('/api/v1/pec').flush(
      { status: 400, code: 'VALIDATION_ERROR', errors: [{ field: 'tarifCnamMillimes', code: 'OUT_OF_RANGE', params: {} }] }, { status: 400, statusText: 'KO' },
    );
    await maj();
    expect(q('pec-tarif-erreur')).toBeTruthy();
  });

  it('S4-14 : plusieurs praticiens : « Choisir… » vide pour qui n’a pas de défaut (jamais imposé), obligatoire ; le défaut du serveur est repris', async () => {
    await monter({ pre: preSaisie({ responsableParDefaut: null }), praticiens: [PRATICIEN_1, PRATICIEN_2] });
    const sel = q<HTMLSelectElement>('pec-responsableId')!;
    expect(sel.value).toBe('');
    expect(sel.querySelector('option')?.textContent).toContain('Choisir');
    await remplirMinimum();
    q('pec-enregistrer')!.click();
    await maj();
    expect(q('pec-responsableId-erreur')).toBeTruthy();
    http.expectNone('/api/v1/pec');
    await saisir('pec-responsableId', PRATICIEN_2.id);
    q('pec-enregistrer')!.click();
    const r = http.expectOne('/api/v1/pec');
    expect(r.request.body.responsableId).toBe(PRATICIEN_2.id);
    r.flush(pec(), { status: 201, statusText: 'Created' });
  });

  it('plusieurs praticiens et défaut du serveur (kiné connecté) : prérempli', async () => {
    await monter({ pre: preSaisie({ responsableParDefaut: PRATICIEN_1 }), praticiens: [PRATICIEN_1, PRATICIEN_2] });
    expect(q<HTMLSelectElement>('pec-responsableId')!.value).toBe(PRATICIEN_1.id);
  });

  it('modification en BROUILLON : tous les champs libres, PUT avec la version', async () => {
    await monter({ existante: pec({ version: 4 }) });
    expect(q<HTMLInputElement>('pec-numeroOrdre')!.disabled).toBe(false);
    expect(q<HTMLInputElement>('pec-tarif')!.value).toBe('11.5');
    await saisir('pec-nbPrescrites', '12');
    q('pec-enregistrer')!.click();
    const r = http.expectOne(`/api/v1/pec/${ID_PEC}`);
    expect(r.request.method).toBe('PUT');
    expect(r.request.body).toMatchObject({ nbPrescrites: 12, version: 4, bureauCnam: '13' });
    r.flush(pec({ nbPrescrites: 12 }));
    expect(navigate).toHaveBeenCalledWith(['/pec', ID_PEC]);
  });

  it('modification d’une PEC CONFIRMEE : champs figés désactivés, le corps complet est envoyé (remplacement)', async () => {
    await monter({ existante: pec({ statutCycle: 'CONFIRMEE', version: 6 }) });
    expect(q('pec-figee')?.textContent).toContain('seuls la fréquence');
    for (const c of ['pec-numeroOrdre', 'pec-annee', 'pec-nbPrescrites', 'pec-tarif', 'pec-affiliationRacine', 'pec-affiliationCle', 'pec-qualite']) {
      expect(q<HTMLInputElement>(c)!.disabled, c).toBe(true);
    }
    expect(q<HTMLInputElement>('bureau-cnam-input')!.disabled).toBe(true);
    await saisir('pec-frequence', '2');
    q('pec-enregistrer')!.click();
    const r = http.expectOne(`/api/v1/pec/${ID_PEC}`);
    expect(r.request.body).toMatchObject({
      bureauCnam: '13', annee: 2026, numeroOrdre: 1, nbPrescrites: 10, tarifCnamMillimes: 11500, frequenceParSemaine: 2, referenceOrdonnance: 'ORD-FICTIVE-1', version: 6,
    });
    r.flush(pec());
  });

  it('PEC_FIGEE : message avec la liste des champs', async () => {
    await monter({ existante: pec({ version: 6 }) });
    q('pec-enregistrer')!.click();
    http.expectOne(`/api/v1/pec/${ID_PEC}`).flush({ status: 409, code: 'PEC_FIGEE', champsManquants: ['tarifCnamMillimes'] }, { status: 409, statusText: 'KO' });
    await maj();
    expect(q('pec-form-erreur')?.getAttribute('data-code')).toBe('PEC_FIGEE');
    expect(q('pec-form-erreur')?.textContent).toContain('ne peuvent plus être modifiés');
    expect(q('pec-form-champ-tarifCnamMillimes')?.textContent).toContain('Tarif CNAM');
  });
});
