import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { afterEach } from 'vitest';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { PARAMETRES, URL_CABINET, URL_FERIES } from '../../testing/agenda.fixtures';
import { chargerTraductionsFr, providersTest } from '../../testing/fixtures';
import { ParametresComponent } from './parametres.component';

describe('ParametresComponent (S3-12 : durée de séance par défaut)', () => {
  let fixture: ComponentFixture<ParametresComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };
  const saisirDans = async (testid: string, valeur: string) => {
    const i = q<HTMLInputElement | HTMLTextAreaElement>(testid)!;
    i.value = valeur;
    i.dispatchEvent(new Event('input'));
    await maj();
  };
  const saisir = (valeur: string) => saisirDans('parametres-duree', valeur);
  const enregistrer = () => q<HTMLButtonElement>('parametres-enregistrer')!.click();
  const FACTURATION = { tauxTvaBp: 700, tarifSeanceDefautMillimes: 26500, identifiantFiscal: '0000000/X/A/M/000', adresse: '1 rue Fictive, Tunis', facturationReelle: false };

  async function monter(charge = true, traductions = false, facturation: Record<string, unknown> = {}) {
    await TestBed.configureTestingModule({ imports: [ParametresComponent], providers: providersTest() }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    if (charge) TestBed.inject(CabinetStore).appliquer({ ...PARAMETRES, dureeSeanceDefautMinutes: 45, ...FACTURATION, ...facturation });
    if (traductions) chargerTraductionsFr();
    fixture = TestBed.createComponent(ParametresComponent);
    el = fixture.nativeElement;
    await maj();
    http.match(URL_FERIES).forEach((r) => r.flush([])); // S3b : la section jours fériés lit sa liste à l'ouverture
    await maj();
  }
  afterEach(() => http.verify());

  it('affiche la durée actuelle, le fuseau en lecture seule et l\'aide « ne modifie pas les séries existantes »', async () => {
    await monter(true, true);
    expect(q<HTMLInputElement>('parametres-duree')!.value).toBe('45');
    expect(q('parametres-fuseau')?.textContent).toBe('Africa/Tunis');
    expect(q('parametres-duree-aide')?.textContent).toContain('Ne modifie pas les séries ni les rendez-vous existants');
    expect(el.textContent).not.toMatch(/\b(parametres|common|validation)\.[A-Za-z]/);
  });

  it('si les paramètres arrivent après l\'ouverture, le champ est alimenté (sans écraser une saisie)', async () => {
    await monter(false);
    http.expectOne(URL_CABINET).flush({ fuseau: 'Africa/Tunis', dureeSeanceDefautMinutes: 20 });
    await maj();
    expect(q<HTMLInputElement>('parametres-duree')!.value).toBe('20');
  });

  it('enregistrer : PATCH {dureeSeanceDefautMinutes} puis message de confirmation', async () => {
    await monter();
    await saisir('20');
    q<HTMLButtonElement>('parametres-enregistrer')!.click();
    const r = http.expectOne(URL_CABINET);
    expect(r.request.method).toBe('PATCH');
    expect(r.request.body).toEqual({ dureeSeanceDefautMinutes: 20 });
    r.flush({ ...PARAMETRES, dureeSeanceDefautMinutes: 20 });
    await maj();
    expect(q('parametres-message')).toBeTruthy();
    expect(TestBed.inject(CabinetStore).dureeSeanceDefautMinutes()).toBe(20);
  });

  it('S3-16 : 4 et 481 refusés avant appel ; 400 OUT_OF_RANGE du serveur affiché sur le champ', async () => {
    await monter();
    for (const d of ['4', '481']) {
      await saisir(d);
      q<HTMLButtonElement>('parametres-enregistrer')!.click();
      await maj();
      expect(q('parametres-duree-erreur'), d).toBeTruthy();
      http.expectNone(URL_CABINET);
    }
    await saisir('100');
    q<HTMLButtonElement>('parametres-enregistrer')!.click();
    http.expectOne(URL_CABINET).flush(
      { status: 400, code: 'VALIDATION_ERROR', errors: [{ field: 'dureeSeanceDefautMinutes', code: 'OUT_OF_RANGE', params: {} }] }, { status: 400, statusText: 'Bad' },
    );
    await maj();
    expect(q('parametres-duree-erreur')?.textContent).toContain('validation.OUT_OF_RANGE');
  });

  it('S3b-1 : la section « Jours fériés du cabinet » est intégrée à l\'écran (aucun nouveau point de menu)', async () => {
    await monter(true, true);
    expect(q('jours-feries')).toBeTruthy();
    expect(q('jours-feries-titre')?.textContent).toContain('Jours fériés du cabinet');
    expect(q('parametres-form')).toBeTruthy();
  });

  describe('S6a-T1 : paramètres de facturation', () => {
    it("affiche la TVA en % (700 bp = 7), le tarif par défaut en DT, l'identifiant fiscal et l'adresse, sans clé brute", async () => {
      await monter(true, true);
      expect(q<HTMLInputElement>('parametres-tva')!.value).toBe('7');
      expect(q<HTMLInputElement>('parametres-tarif')!.value).toBe('26,500');
      expect(q<HTMLInputElement>('parametres-identifiant-fiscal')!.value).toBe('0000000/X/A/M/000');
      expect(q<HTMLTextAreaElement>('parametres-adresse')!.value).toBe('1 rue Fictive, Tunis');
      expect(el.textContent).not.toMatch(/\b(parametres|common|validation|facture|devise)\.[A-Za-z]/);
    });

    it('sans tarif par défaut, le champ est vide', async () => {
      await monter(true, true, { tarifSeanceDefautMillimes: null });
      expect(q<HTMLInputElement>('parametres-tarif')!.value).toBe('');
    });

    it("l'aide dit que la TVA n'est pas validée par un comptable", async () => {
      await monter(true, true);
      expect(q('parametres-tva-aide')?.textContent).toContain('pas validé par un comptable');
    });

    it("MODE ESSAI : le bandeau est visible tant que la facturation n'est pas réelle, avec le libellé « sans valeur fiscale »", async () => {
      await monter(true, true, { facturationReelle: false });
      expect(q('parametres-bandeau-essai')).toBeTruthy();
      expect(q('parametres-bandeau-essai')?.textContent).toContain('sans valeur fiscale');
      expect(q('parametres-bandeau-essai')?.getAttribute('role')).toBe('status');
      expect(q('parametres-bandeau-essai')?.textContent).toContain('E‑0001/2026'); // COSM-2 : tiret insécable, le numéro ne se coupe pas
    });

    it("facturation réelle : aucun bandeau d'essai", async () => {
      await monter(true, true, { facturationReelle: true });
      expect(q('parametres-bandeau-essai')).toBeNull();
    });

    it('régler la TVA à 0 : PATCH {tauxTvaBp: 0} SEULEMENT (les autres champs ne bougent pas)', async () => {
      await monter();
      await saisirDans('parametres-tva', '0');
      enregistrer();
      const r = http.expectOne(URL_CABINET);
      expect(r.request.method).toBe('PATCH');
      expect(r.request.body).toEqual({ tauxTvaBp: 0 });
      r.flush({ ...PARAMETRES, ...FACTURATION, tauxTvaBp: 0 });
      await maj();
      expect(q('parametres-message')).toBeTruthy();
      expect(TestBed.inject(CabinetStore).tauxTvaBp()).toBe(0);
    });

    it('TVA 7,5 % et tarif 30 DT : convertis en 750 bp et 30000 millimes entiers', async () => {
      await monter();
      await saisirDans('parametres-tva', '7,5');
      await saisirDans('parametres-tarif', '30');
      enregistrer();
      const r = http.expectOne(URL_CABINET);
      expect(r.request.body).toEqual({ tauxTvaBp: 750, tarifSeanceDefautMillimes: 30000 });
      r.flush({ ...PARAMETRES, ...FACTURATION, tauxTvaBp: 750, tarifSeanceDefautMillimes: 30000 });
    });

    it('identifiant fiscal et adresse : envoyés rognés quand ils changent', async () => {
      await monter();
      await saisirDans('parametres-identifiant-fiscal', '  1234567/A/B/C/000 ');
      await saisirDans('parametres-adresse', ' 5 avenue Fictive ');
      enregistrer();
      const r = http.expectOne(URL_CABINET);
      expect(r.request.body).toEqual({ identifiantFiscal: '1234567/A/B/C/000', adresse: '5 avenue Fictive' });
      r.flush({ ...PARAMETRES, ...FACTURATION });
    });

    it.each([
      ['parametres-tva', 'abc', 'parametres-tva-erreur'],
      ['parametres-tva', '100,01', 'parametres-tva-erreur'],
      ['parametres-tva', '7,255', 'parametres-tva-erreur'],
      ['parametres-tva', '', 'parametres-tva-erreur'],
      ['parametres-tarif', '0', 'parametres-tarif-erreur'],
      ['parametres-tarif', '1,2345', 'parametres-tarif-erreur'],
      ['parametres-tarif', 'xx', 'parametres-tarif-erreur'],
    ])('%s = « %s » : refusé avant tout appel, erreur sur le champ', async (champ, valeur, erreur) => {
      await monter(true, true);
      await saisirDans(champ, valeur);
      enregistrer();
      await maj();
      expect(q(erreur), `${champ} ${valeur}`).toBeTruthy();
      http.expectNone(URL_CABINET);
    });

    it('TVA 100 et tarif 0,001 sont acceptés (bornes du contrat : 0 à 10000 bp, tarif >= 1 millime)', async () => {
      await monter();
      await saisirDans('parametres-tva', '100');
      await saisirDans('parametres-tarif', '0,001');
      enregistrer();
      const r = http.expectOne(URL_CABINET);
      expect(r.request.body).toEqual({ tauxTvaBp: 10000, tarifSeanceDefautMillimes: 1 });
      r.flush({ ...PARAMETRES, ...FACTURATION });
    });

    it('400 OUT_OF_RANGE du serveur sur tauxTvaBp : message sur le champ TVA', async () => {
      await monter(true, true);
      await saisirDans('parametres-tva', '50');
      enregistrer();
      http.expectOne(URL_CABINET).flush(
        { status: 400, code: 'VALIDATION_ERROR', errors: [{ field: 'tauxTvaBp', code: 'OUT_OF_RANGE', params: {} }] }, { status: 400, statusText: 'Bad' },
      );
      await maj();
      expect(q('parametres-tva-erreur')?.textContent).toContain('Valeur hors limites');
    });

    it('400 sur tarifSeanceDefautMillimes et INVALID_LENGTH sur adresse : un message par champ', async () => {
      await monter(true, true);
      await saisirDans('parametres-tarif', '10');
      await saisirDans('parametres-adresse', 'x');
      enregistrer();
      http.expectOne(URL_CABINET).flush(
        { status: 400, code: 'VALIDATION_ERROR', errors: [
          { field: 'tarifSeanceDefautMillimes', code: 'OUT_OF_RANGE', params: {} }, { field: 'adresse', code: 'INVALID_LENGTH', params: {} },
        ] }, { status: 400, statusText: 'Bad' },
      );
      await maj();
      expect(q('parametres-tarif-erreur')?.textContent).toContain('Valeur hors limites');
      expect(q('parametres-adresse-erreur')?.textContent).toContain('Longueur invalide');
    });

    it("contrat : une chaîne blanche EFFACE : identifiant fiscal et adresse vidés partent en '' (PATCH), le champ reste vide après l'enregistrement", async () => {
      await monter();
      await saisirDans('parametres-identifiant-fiscal', '   ');
      await saisirDans('parametres-adresse', '');
      enregistrer();
      const r = http.expectOne(URL_CABINET);
      expect(r.request.method).toBe('PATCH');
      expect(r.request.body).toEqual({ identifiantFiscal: '', adresse: '' });
      r.flush({ ...PARAMETRES, ...FACTURATION, identifiantFiscal: null, adresse: null });
      await maj();
      expect(q('parametres-message')).toBeTruthy();
      expect(q<HTMLInputElement>('parametres-identifiant-fiscal')!.value).toBe('');
      expect(q<HTMLTextAreaElement>('parametres-adresse')!.value).toBe('');
    });

    it("identifiant fiscal et adresse déjà vides et laissés vides : rien n'est envoyé", async () => {
      await monter(true, false, { identifiantFiscal: null, adresse: null });
      enregistrer();
      await maj();
      http.expectNone(URL_CABINET);
    });

    it("M-1 : le tarif par défaut n'est pas effaçable : vidé alors qu'une valeur existe => erreur de champ REQUIRED, aucun appel", async () => {
      await monter(true, true);
      await saisirDans('parametres-tarif', '  ');
      enregistrer();
      await maj();
      http.expectNone(URL_CABINET);
      expect(q('parametres-tarif-erreur')?.textContent).toContain('Champ obligatoire');
    });

    it('M-2 : tarif au-delà de 100 000 DT refusé avec un message citant le plafond ; 100 000 DT pile accepté (100000000 millimes)', async () => {
      await monter(true, true);
      await saisirDans('parametres-tarif', '100000,001');
      enregistrer();
      await maj();
      http.expectNone(URL_CABINET);
      expect(q('parametres-tarif-erreur')?.textContent).toContain('100 000 DT');
      await saisirDans('parametres-tarif', '100 000');
      enregistrer();
      const r = http.expectOne(URL_CABINET);
      expect(r.request.body).toEqual({ tarifSeanceDefautMillimes: 100000000 });
      r.flush({ ...PARAMETRES, ...FACTURATION, tarifSeanceDefautMillimes: 100000000 });
    });

    it('M-2 : une saisie énorme ne produit ni NaN ni appel (format invalide)', async () => {
      await monter(true, true);
      await saisirDans('parametres-tarif', '9'.repeat(40));
      enregistrer();
      await maj();
      http.expectNone(URL_CABINET);
      expect(q('parametres-tarif-erreur')).toBeTruthy();
    });

    it('longueurs du contrat : identifiant fiscal 40 caractères, adresse 200', async () => {
      await monter();
      expect(q<HTMLInputElement>('parametres-identifiant-fiscal')!.getAttribute('maxlength')).toBe('40');
      expect(q<HTMLTextAreaElement>('parametres-adresse')!.getAttribute('maxlength')).toBe('200');
    });

    it("rien n'a changé : aucun appel, message de confirmation", async () => {
      await monter();
      enregistrer();
      await maj();
      http.expectNone(URL_CABINET);
      expect(q('parametres-message')).toBeTruthy();
    });

    it('saisie décimale adaptée à la tablette', async () => {
      await monter();
      expect(q<HTMLInputElement>('parametres-tva')!.getAttribute('inputmode')).toBe('decimal');
      expect(q<HTMLInputElement>('parametres-tarif')!.getAttribute('inputmode')).toBe('decimal');
    });
  });

  it('403 : message error.ACCES_REFUSE', async () => {
    await monter();
    await saisir('20');
    q<HTMLButtonElement>('parametres-enregistrer')!.click();
    http.expectOne(URL_CABINET).flush({ status: 403, code: 'ACCES_REFUSE' }, { status: 403, statusText: 'Forbidden' });
    await maj();
    expect(q('parametres-erreur')?.textContent).toContain('error.ACCES_REFUSE');
  });

  describe('correction testeur (captures 10c et 12b) : aides et libellés de la section Facturation', () => {
    it('les aides (mat-hint) ne sont pas à hauteur fixe : un texte long pousse le champ suivant au lieu de le recouvrir', async () => {
      await monter(true, true);
      const champs = Array.from(el.querySelectorAll('mat-form-field'));
      expect(champs.length).toBe(6); // S7a : + le seuil d'alerte « à déclarer »
      for (const c of champs) expect(c.querySelector('.mat-mdc-form-field-subscript-dynamic-size'), c.textContent ?? '').toBeTruthy();
    });

    it('les libellés restent au-dessus des valeurs préremplies (étiquette toujours flottante) même si les valeurs arrivent après l’affichage', async () => {
      await monter(false, true);
      http.expectOne(URL_CABINET).flush({ ...PARAMETRES, ...FACTURATION });
      await maj();
      const champs = Array.from(el.querySelectorAll('mat-form-field'));
      for (const c of champs) expect(c.classList.contains('mat-mdc-form-field-label-always-float'), c.textContent ?? '').toBe(true);
      expect(q<HTMLInputElement>('parametres-tarif')!.value).toBe('26,500');
    });
  });

  describe('S7a : seuil d’alerte « à déclarer » (L1.11, PATCH /cabinet/parametres, CABINET_PARAMETRER)', () => {
    it('affiche le seuil du cabinet (30 par défaut) avec son aide « réglage de confort, sans portée légale »', async () => {
      await monter(true, true);
      expect(q<HTMLInputElement>('parametres-seuil-declaration')!.value).toBe('30');
      expect(q('parametres-seuil-declaration-aide')?.textContent).toContain('sans portée légale');
      expect(el.textContent).not.toMatch(/(parametres|common|validation)\.[A-Za-z]/);
    });

    it('un seuil lu du serveur alimente le champ (7 jours)', async () => {
      await monter(true, true, { seuilAlerteDeclarationJours: 7 });
      expect(q<HTMLInputElement>('parametres-seuil-declaration')!.value).toBe('7');
    });

    it('enregistrer : PATCH {seuilAlerteDeclarationJours} SEUL (les champs inchangés ne partent pas)', async () => {
      await monter(true, true);
      await saisirDans('parametres-seuil-declaration', '45');
      enregistrer();
      const r = http.expectOne(URL_CABINET);
      expect(r.request.method).toBe('PATCH');
      expect(r.request.body).toEqual({ seuilAlerteDeclarationJours: 45 });
      r.flush({ ...PARAMETRES, ...FACTURATION, dureeSeanceDefautMinutes: 45, seuilAlerteDeclarationJours: 45 });
      await maj();
      expect(q('parametres-message')).toBeTruthy();
      expect(TestBed.inject(CabinetStore).seuilAlerteDeclarationJours()).toBe(45);
    });

    it('0, 366 et 1,5 sont refusés AVANT tout appel avec un message à côté du champ ; 1 et 365 passent', async () => {
      await monter(true, true);
      for (const v of ['0', '366', '1.5']) {
        await saisirDans('parametres-seuil-declaration', v);
        enregistrer();
        await maj();
        expect(q('parametres-seuil-declaration-erreur'), v).toBeTruthy();
        http.expectNone(URL_CABINET);
      }
      for (const v of ['1', '365']) {
        await saisirDans('parametres-seuil-declaration', v);
        enregistrer();
        const r = http.expectOne(URL_CABINET);
        expect(r.request.body).toEqual({ seuilAlerteDeclarationJours: Number(v) });
        r.flush({ ...PARAMETRES, ...FACTURATION, dureeSeanceDefautMinutes: 45, seuilAlerteDeclarationJours: Number(v) });
        await maj();
      }
    });

    it('400 OUT_OF_RANGE du serveur : le message s’affiche sur le champ du seuil', async () => {
      await monter(true, true);
      await saisirDans('parametres-seuil-declaration', '90');
      enregistrer();
      http.expectOne(URL_CABINET).flush({ status: 400, code: 'VALIDATION_ERROR', errors: [{ field: 'seuilAlerteDeclarationJours', code: 'OUT_OF_RANGE' }] }, { status: 400, statusText: 'KO' });
      await maj();
      expect(q('parametres-seuil-declaration-erreur')?.textContent).toContain('Valeur hors limites');
    });
  });
});
