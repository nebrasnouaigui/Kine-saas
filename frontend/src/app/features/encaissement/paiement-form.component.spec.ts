import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { afterEach } from 'vitest';
import { Encaissement, PaiementEmis } from '../../core/api/encaissement.models';
import { ID_ENC, URL_PAIEMENTS, encaissementPec, encaissementPaye, paiementEmis } from '../../testing/encaissement.fixtures';
import { chargerTraductionsFr, providersTest } from '../../testing/fixtures';
import { erreur400 } from '../../testing/patients.fixtures';
import { PaiementFormComponent } from './paiement-form.component';

describe('PaiementFormComponent (S6a-2, S6a-3, S6a-11 : montant proposé = solde, maximum = solde, mode fixe)', () => {
  let fixture: ComponentFixture<PaiementFormComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  let payes: PaiementEmis[];
  let recharges: number;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };
  const saisir = async (v: string) => {
    const i = q<HTMLInputElement>('paiement-montant')!;
    i.value = v;
    i.dispatchEvent(new Event('input'));
    await maj();
  };
  const valider = () => q<HTMLButtonElement>('paiement-enregistrer')!.click();

  async function monter(enc: Encaissement = encaissementPec()) {
    payes = [];
    recharges = 0;
    await TestBed.configureTestingModule({ imports: [PaiementFormComponent], providers: providersTest() }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    chargerTraductionsFr();
    fixture = TestBed.createComponent(PaiementFormComponent);
    fixture.componentRef.setInput('encaissement', enc);
    fixture.componentInstance.paye.subscribe((p) => payes.push(p));
    fixture.componentInstance.recharger.subscribe(() => recharges++);
    el = fixture.nativeElement;
    await maj();
  }
  afterEach(() => http.verify());

  it('propose le solde restant (15,000) et ESPECES par défaut : un seul clic pour encaisser ; libellés réels, aucune clé brute', async () => {
    await monter();
    expect(q<HTMLInputElement>('paiement-montant')!.value).toBe('15,000');
    expect(q<HTMLInputElement>('paiement-mode-ESPECES')!.checked).toBe(true);
    expect(el.textContent).not.toMatch(/\b(encaissement|mode|validation|devise|error)\.[A-Za-z]/);
    expect(el.textContent).toContain('Espèces');
  });

  it('envoie le montant en millimes entiers, le mode choisi et la version de l\'encaissement', async () => {
    await monter(encaissementPec({ version: 4 }));
    q<HTMLInputElement>('paiement-mode-CHEQUE')!.click();
    await saisir('10');
    valider();
    const r = http.expectOne(URL_PAIEMENTS(ID_ENC));
    expect(r.request.body).toEqual({ montantMillimes: 10000, mode: 'CHEQUE', version: 4 });
    r.flush(paiementEmis(), { status: 201, statusText: 'Created' });
    await maj();
    expect(payes.length).toBe(1);
  });

  it('les trois modes existent et rien d\'autre (liste fixe ESPECES, CHEQUE, VIREMENT)', async () => {
    await monter();
    const modes = Array.from(el.querySelectorAll<HTMLInputElement>('input[type=radio]')).map((i) => i.value);
    expect(modes).toEqual(['ESPECES', 'CHEQUE', 'VIREMENT']);
  });

  it('maximum = solde : 15,001 est refusé côté client, aucune requête', async () => {
    await monter();
    await saisir('15,001');
    valider();
    await maj();
    expect(q('paiement-montant-erreur')?.textContent).toContain('dépasser le solde');
    http.expectNone(URL_PAIEMENTS(ID_ENC));
  });

  it('refuse 0, une saisie non numérique et un montant au-delà du plafond (aucun flottant : 15,0001 refusé)', async () => {
    await monter();
    for (const v of ['0', 'abc', '15,0001', '-5']) {
      await saisir(v);
      valider();
      await maj();
      expect(q('paiement-montant-erreur'), v).toBeTruthy();
    }
    http.expectNone(URL_PAIEMENTS(ID_ENC));
  });

  it('un montant égal au solde est accepté (borne incluse)', async () => {
    await monter();
    valider();
    http.expectOne(URL_PAIEMENTS(ID_ENC)).flush(paiementEmis(), { status: 201, statusText: 'Created' });
    await maj();
    expect(payes.length).toBe(1);
  });

  it('400 OUT_OF_RANGE du serveur sur montantMillimes : reporté sur le champ', async () => {
    await monter();
    valider();
    http.expectOne(URL_PAIEMENTS(ID_ENC)).flush(erreur400(['montantMillimes', 'OUT_OF_RANGE']), { status: 400, statusText: 'Bad Request' });
    await maj();
    expect(q('paiement-montant-erreur')?.textContent).toContain('hors limites');
    expect(payes.length).toBe(0);
  });

  it('409 VERSION_CONFLICT (double soumission) : message, et demande de rechargement de l\'encaissement au parent', async () => {
    await monter();
    valider();
    http.expectOne(URL_PAIEMENTS(ID_ENC)).flush({ status: 409, code: 'VERSION_CONFLICT' }, { status: 409, statusText: 'Conflict' });
    await maj();
    expect(q('paiement-erreur')?.getAttribute('data-code')).toBe('VERSION_CONFLICT');
    expect(q('paiement-erreur')?.getAttribute('data-raison')).toBe('ENCAISSEMENT');
    expect(q('paiement-erreur')?.textContent).toContain('Cet encaissement vient d');
    expect(recharges).toBe(1);
  });

  it('409 ENCAISSEMENT_ABANDONNE : message traduit', async () => {
    await monter();
    valider();
    http.expectOne(URL_PAIEMENTS(ID_ENC)).flush({ status: 409, code: 'ENCAISSEMENT_ABANDONNE' }, { status: 409, statusText: 'Conflict' });
    await maj();
    expect(q('paiement-erreur')?.textContent).toContain('abandonné');
  });

  it('un seul envoi à la fois : le bouton est désactivé pendant la requête (anti double clic)', async () => {
    await monter();
    valider();
    await maj();
    expect(q<HTMLButtonElement>('paiement-enregistrer')!.disabled).toBe(true);
    valider();
    http.expectOne(URL_PAIEMENTS(ID_ENC)).flush(paiementEmis(), { status: 201, statusText: 'Created' });
  });

  it('après un paiement partiel, le montant proposé suit le nouveau solde (5,000)', async () => {
    await monter();
    fixture.componentRef.setInput('encaissement', encaissementPaye({ soldeMillimes: 5000, totalPayeMillimes: 10000 }));
    await maj();
    expect(q<HTMLInputElement>('paiement-montant')!.value).toBe('5,000');
  });

  it('le résumé d\'erreur est dans une région aria-live (annonce aux lecteurs d\'écran)', async () => {
    await monter();
    expect(q('paiement-erreur-region')?.getAttribute('aria-live')).toBe('polite');
  });

  it('U3b.6 : le bouton est le principal de l\u2019encaissement : « Encaisser », puis « Encaisser le reste » quand une partie est déjà payée', async () => {
    await monter(encaissementPec());
    expect(q('paiement-enregistrer')?.textContent?.trim()).toBe('Encaisser');
    TestBed.resetTestingModule();
    await monter(encaissementPec({ version: 1, totalPayeMillimes: 10000, soldeMillimes: 5000 }));
    expect(q('paiement-enregistrer')?.textContent?.trim()).toBe('Encaisser le reste');
  });
});
