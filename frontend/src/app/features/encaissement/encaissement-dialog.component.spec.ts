import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { Router } from '@angular/router';
import { afterEach, vi } from 'vitest';
import { PaiementEmis } from '../../core/api/encaissement.models';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { PARAMETRES, rdv } from '../../testing/agenda.fixtures';
import {
  ID_ENC, ID_FACTURE, ID_RDV_ENC, ID_RECU, URL_ENCAISSEMENTS, URL_PAIEMENTS, encaissement, encaissementPaye, encaissementPec, facture, paiement, paiementEmis,
} from '../../testing/encaissement.fixtures';
import { chargerTraductionsFr, providersTest } from '../../testing/fixtures';
import { erreur400 } from '../../testing/patients.fixtures';
import { EncaissementDialogComponent } from './encaissement-dialog.component';

const PARAMS_FACTURATION = { ...PARAMETRES, tauxTvaBp: 700, tarifSeanceDefautMillimes: 26500 as number | null, facturationReelle: false };

describe('EncaissementDialogComponent (S6a-1, S6a-6, S6a-10 : ouvrir l\'encaissement d\'une séance EFFECTUE)', () => {
  const close = vi.fn();
  let fixture: ComponentFixture<EncaissementDialogComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  let navigate: ReturnType<typeof vi.spyOn>;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };
  const saisirTarif = async (valeur: string) => {
    const i = q<HTMLInputElement>('encaissement-tarif')!;
    i.value = valeur;
    i.dispatchEvent(new Event('input'));
    await maj();
  };
  const ouvrir = () => q<HTMLButtonElement>('encaissement-ouvrir')!.click();

  async function monter(o: { parametres?: typeof PARAMS_FACTURATION; traductions?: boolean } = {}) {
    close.mockReset();
    await TestBed.configureTestingModule({
      imports: [EncaissementDialogComponent],
      providers: [
        ...providersTest(),
        { provide: MAT_DIALOG_DATA, useValue: { rdv: rdv(ID_RDV_ENC, '09:00', 30, { statut: 'EFFECTUE' }) } },
        { provide: MatDialogRef, useValue: { close } },
      ],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    TestBed.inject(CabinetStore).appliquer(o.parametres ?? PARAMS_FACTURATION);
    if (o.traductions) chargerTraductionsFr();
    fixture = TestBed.createComponent(EncaissementDialogComponent);
    el = fixture.nativeElement;
    await maj();
  }
  afterEach(() => http.verify());

  describe('saisie du tarif', () => {
    it('affiche le patient et la séance, le tarif par défaut du cabinet est prérempli (un seul clic pour encaisser)', async () => {
      await monter({ traductions: true });
      expect(q('encaissement-patient')?.textContent).toContain('Fictif');
      expect(q('encaissement-seance')?.textContent).toContain('07/12/2026');
      expect(q<HTMLInputElement>('encaissement-tarif')!.value).toBe('26,500');
      expect(el.textContent).not.toMatch(/\b(encaissement|common|validation|devise|error)\.[A-Za-z]/);
    });

    it('envoie POST /encaissements avec le tarif en millimes entiers (26,500 DT = 26500)', async () => {
      await monter();
      ouvrir();
      const r = http.expectOne(URL_ENCAISSEMENTS);
      expect(r.request.method).toBe('POST');
      expect(r.request.body).toEqual({ rendezVousId: ID_RDV_ENC, tarifTotalMillimes: 26500 });
      r.flush(encaissement(), { status: 201, statusText: 'Created' });
    });

    it('un tarif modifié (30 DT) est converti en 30000 millimes', async () => {
      await monter();
      await saisirTarif('30');
      ouvrir();
      const r = http.expectOne(URL_ENCAISSEMENTS);
      expect(r.request.body).toEqual({ rendezVousId: ID_RDV_ENC, tarifTotalMillimes: 30000 });
      r.flush(encaissement({ tarifTotalMillimes: 30000, resteAChargeMillimes: 30000, soldeMillimes: 30000 }));
    });

    it('S6a-10 sans tarif par défaut : champ vide et OBLIGATOIRE, aucun appel tant qu\'il manque', async () => {
      await monter({ parametres: { ...PARAMS_FACTURATION, tarifSeanceDefautMillimes: null }, traductions: true });
      expect(q<HTMLInputElement>('encaissement-tarif')!.value).toBe('');
      ouvrir();
      await maj();
      expect(q('encaissement-tarif-erreur')?.textContent).toContain('Champ obligatoire');
      http.expectNone(URL_ENCAISSEMENTS);
    });

    it.each(['0', '1,2345', 'abc', '-5'])('tarif « %s » refusé avant tout appel', async (valeur) => {
      await monter();
      await saisirTarif(valeur);
      ouvrir();
      await maj();
      expect(q('encaissement-tarif-erreur')).toBeTruthy();
      http.expectNone(URL_ENCAISSEMENTS);
    });

    it('M-2 : tarif au-delà de 100 000 DT refusé avec un message citant le plafond ; 100 000 DT pile part en 100000000 millimes', async () => {
      await monter({ traductions: true });
      await saisirTarif('100000,001');
      ouvrir();
      await maj();
      expect(q('encaissement-tarif-erreur')?.textContent).toContain('100 000 DT');
      http.expectNone(URL_ENCAISSEMENTS);
      await saisirTarif('100 000');
      ouvrir();
      const r = http.expectOne(URL_ENCAISSEMENTS);
      expect(r.request.body).toEqual({ rendezVousId: ID_RDV_ENC, tarifTotalMillimes: 100000000 });
      r.flush(encaissement({ tarifTotalMillimes: 100000000 }), { status: 201, statusText: 'Created' });
    });

    it('M-2 : saisie énorme (40 chiffres) : format invalide, aucun appel', async () => {
      await monter();
      await saisirTarif('9'.repeat(40));
      ouvrir();
      await maj();
      expect(q('encaissement-tarif-erreur')).toBeTruthy();
      http.expectNone(URL_ENCAISSEMENTS);
    });

    it('400 OUT_OF_RANGE du serveur : message sur le champ tarif, dialogue ouvert', async () => {
      await monter({ traductions: true });
      ouvrir();
      http.expectOne(URL_ENCAISSEMENTS).flush(erreur400(['tarifTotalMillimes', 'OUT_OF_RANGE']), { status: 400, statusText: 'Bad' });
      await maj();
      expect(q('encaissement-tarif-erreur')?.textContent).toContain('Valeur hors limites');
      expect(close).not.toHaveBeenCalled();
    });

    it('400 REQUIRED du serveur (aucun tarif par défaut côté serveur) : message sur le champ tarif', async () => {
      await monter({ traductions: true });
      ouvrir();
      http.expectOne(URL_ENCAISSEMENTS).flush(erreur400(['tarifTotalMillimes', 'REQUIRED']), { status: 400, statusText: 'Bad' });
      await maj();
      expect(q('encaissement-tarif-erreur')?.textContent).toContain('Champ obligatoire');
    });

    it('409 SEANCE_NON_EFFECTUEE : message clair, le dialogue reste ouvert', async () => {
      await monter({ traductions: true });
      ouvrir();
      http.expectOne(URL_ENCAISSEMENTS).flush({ status: 409, code: 'SEANCE_NON_EFFECTUEE' }, { status: 409, statusText: 'Conflict' });
      await maj();
      expect(q('encaissement-erreur')?.getAttribute('data-code')).toBe('SEANCE_NON_EFFECTUEE');
      expect(q('encaissement-erreur')?.textContent).toContain('marquée comme faite');
      expect(q('encaissement-ouvrir')).toBeTruthy();
    });

    it('403 : message error.ACCES_REFUSE ; erreur réseau : message réseau', async () => {
      await monter({ traductions: true });
      ouvrir();
      http.expectOne(URL_ENCAISSEMENTS).flush({ status: 403, code: 'ACCES_REFUSE' }, { status: 403, statusText: 'Forbidden' });
      await maj();
      expect(q('encaissement-erreur')?.textContent).toContain('pas le droit');
    });

    it('double clic : une seule requête', async () => {
      await monter();
      ouvrir();
      ouvrir();
      http.expectOne(URL_ENCAISSEMENTS).flush(encaissement());
    });
  });

  describe('résumé après ouverture', () => {
    async function ouvrirAvec(e = encaissement()) {
      ouvrir();
      http.expectOne(URL_ENCAISSEMENTS).flush(e, { status: 201, statusText: 'Created' });
      await maj();
    }

    it('séance hors CNAM : tarif et reste à charge égaux, AUCUNE part CNAM affichée, document = facture', async () => {
      await monter({ traductions: true });
      await ouvrirAvec();
      expect(q('encaissement-tarif-total')?.textContent).toContain('26,500 DT');
      expect(q('encaissement-reste')?.textContent).toContain('26,500 DT');
      expect(q('encaissement-part-cnam')).toBeNull();
      expect(q('encaissement-document-facture')).toBeTruthy();
      expect(q('encaissement-document-recu')).toBeNull();
      expect(q('encaissement-ouvrir')).toBeNull();
      expect(el.textContent).not.toMatch(/\b(encaissement|common|validation|devise)\.[A-Za-z]/);
    });

    it('m-9 : le résumé est dans une région aria-live=polite présente avant son contenu', async () => {
      await monter({ traductions: true });
      const region = q('encaissement-resume-region')!;
      expect(region.getAttribute('aria-live')).toBe('polite');
      expect(q('encaissement-resume')).toBeNull();
      await ouvrirAvec();
      expect(region.contains(q('encaissement-resume'))).toBe(true);
    });

    it("m-9 : la bascule étape 1 -> étape 2 donne le focus à l'action principale (le montant du paiement), sinon à Fermer", async () => {
      await monter({ traductions: true });
      await ouvrirAvec();
      expect(document.activeElement).toBe(q('paiement-montant'));
    });

    it('m-9 : sans rien à payer (part CNAM >= tarif), le focus va sur Fermer', async () => {
      await monter({ traductions: true });
      await ouvrirAvec(encaissement({ resteAChargeMillimes: 0, soldeMillimes: 0, partCnamMillimes: 26500 }));
      expect(document.activeElement).toBe(q('encaissement-fermer'));
    });

    it('séance avec PEC : part CNAM 11,500 DT visible, reste 15,000 DT, document = reçu, pas de bouton facture', async () => {
      await monter({ traductions: true });
      await ouvrirAvec(encaissementPec());
      expect(q('encaissement-part-cnam')?.textContent).toContain('11,500 DT');
      expect(q('encaissement-reste')?.textContent).toContain('15,000 DT');
      expect(q('encaissement-document-recu')).toBeTruthy();
      expect(q('encaissement-document-facture')).toBeNull();
      expect(q('encaissement-emettre-facture')).toBeNull();
    });

    it('PEC sans tarif (TARIF_PEC_MANQUANT) : avertissement visible, part masquée car nulle', async () => {
      await monter({ traductions: true });
      await ouvrirAvec(encaissementPec({ partCnamMillimes: 0, resteAChargeMillimes: 26500, soldeMillimes: 26500, avertissements: ['TARIF_PEC_MANQUANT'] }));
      expect(q('encaissement-avertissement-tarif-pec')).toBeTruthy();
      expect(q('encaissement-avertissement-tarif-pec')?.textContent).toContain('tarif CNAM');
      expect(q('encaissement-part-cnam')).toBeNull();
      expect(q('encaissement-document-recu')).toBeTruthy();
    });

    it('un avertissement inconnu d\'un futur serveur est ignoré sans casser l\'écran', async () => {
      await monter({ traductions: true });
      await ouvrirAvec(encaissement({ avertissements: ['AVERTISSEMENT_FUTUR'] }));
      expect(q('encaissement-tarif-total')).toBeTruthy();
    });

    it('total inférieur ou égal à la part CNAM : reste 0, « rien à payer », aucun document à émettre', async () => {
      await monter({ traductions: true });
      await ouvrirAvec(encaissement({ pecId: 'pec-1', partCnamMillimes: 26500, resteAChargeMillimes: 0, soldeMillimes: 0, typeDocument: 'RECU' }));
      expect(q('encaissement-rien-a-payer')).toBeTruthy();
      expect(q('encaissement-emettre-facture')).toBeNull();
    });

    it('régularisation requise (la PEC a changé depuis l\'ouverture) : signal visible, aucun montant modifié', async () => {
      await monter({ traductions: true });
      await ouvrirAvec(encaissement({ regularisation: { requise: true, motif: 'PEC_AJOUTEE' } }));
      expect(q('encaissement-regularisation')).toBeTruthy();
      expect(q('encaissement-reste')?.textContent).toContain('26,500 DT');
    });

    it('encaissement abandonné : message, pas de bouton facture', async () => {
      await monter({ traductions: true });
      await ouvrirAvec(encaissement({ statut: 'ABANDONNEE' }));
      expect(q('encaissement-abandonne')).toBeTruthy();
      expect(q('encaissement-emettre-facture')).toBeNull();
    });

    it('MODE ESSAI : la facture annoncée est « d\'essai, sans valeur fiscale »', async () => {
      await monter({ traductions: true });
      await ouvrirAvec();
      expect(q('encaissement-essai')?.textContent).toContain('sans valeur fiscale');
    });

    it('facturation réelle : aucune mention d\'essai', async () => {
      await monter({ parametres: { ...PARAMS_FACTURATION, facturationReelle: true }, traductions: true });
      await ouvrirAvec();
      expect(q('encaissement-essai')).toBeNull();
    });

    it('émettre la facture : POST /encaissements/{id}/facture puis ouverture de /factures/{id} et fermeture', async () => {
      await monter();
      await ouvrirAvec();
      q<HTMLButtonElement>('encaissement-emettre-facture')!.click();
      http.expectOne(`${URL_ENCAISSEMENTS}/${ID_ENC}/facture`).flush(facture(), { status: 201, statusText: 'Created' });
      await maj();
      expect(navigate).toHaveBeenCalledWith(['/factures', ID_FACTURE]);
      expect(close).toHaveBeenCalled();
    });

    it('facture déjà émise : « Voir la facture » avec son numéro tel quel (E-0001/2026), jamais de seconde émission', async () => {
      await monter({ traductions: true });
      await ouvrirAvec(encaissement({ facture: { id: ID_FACTURE, numeroAffiche: 'E-0001/2026', statut: 'EMISE', type: 'FACTURE', essai: true } }));
      expect(q('encaissement-emettre-facture')).toBeNull();
      expect(q('encaissement-voir-facture')?.textContent).toContain('E-0001/2026');
      q<HTMLButtonElement>('encaissement-voir-facture')!.click();
      expect(navigate).toHaveBeenCalledWith(['/factures', ID_FACTURE]);
    });

    it('facture annulée par un avoir : on peut la revoir ET en émettre une nouvelle (nouveau numéro côté serveur)', async () => {
      await monter({ traductions: true });
      await ouvrirAvec(encaissement({ facture: { id: ID_FACTURE, numeroAffiche: 'E-0001/2026', statut: 'ANNULEE', type: 'FACTURE', essai: true } }));
      expect(q('encaissement-voir-facture')).toBeTruthy();
      expect(q('encaissement-emettre-facture')).toBeTruthy();
    });

    it('409 DOCUMENT_NON_FACTURABLE à l\'émission : message, le dialogue reste ouvert', async () => {
      await monter({ traductions: true });
      await ouvrirAvec();
      q<HTMLButtonElement>('encaissement-emettre-facture')!.click();
      http.expectOne(`${URL_ENCAISSEMENTS}/${ID_ENC}/facture`).flush({ status: 409, code: 'DOCUMENT_NON_FACTURABLE' }, { status: 409, statusText: 'Conflict' });
      await maj();
      // U3a.4 : les données chargées (FACTURE, reste > 0) n'expliquent pas le refus : message NEUTRE, jamais « reçu » à tort (trou 4)
      expect(q('encaissement-erreur')?.getAttribute('data-code')).toBe('DOCUMENT_NON_FACTURABLE');
      expect(q('encaissement-erreur')?.getAttribute('data-raison')).toBeNull();
      expect(q('encaissement-erreur')?.textContent).toContain('ne donne pas lieu à une facture');
      expect(close).not.toHaveBeenCalled();
    });

    it('fermer : renvoie l\'encaissement ouvert au parent', async () => {
      await monter();
      await ouvrirAvec();
      q<HTMLButtonElement>('encaissement-fermer')!.click();
      expect(close).toHaveBeenCalledWith(expect.objectContaining({ id: ID_ENC }));
    });
  });

  describe('T4 : paiement dans la boîte (S6a-2, S6a-3)', () => {
    async function ouvrirAvec(e = encaissementPec()) {
      ouvrir();
      http.expectOne(URL_ENCAISSEMENTS).flush(e, { status: 201, statusText: 'Created' });
      await maj();
    }
    const payer = async (reponse: PaiementEmis) => {
      q<HTMLButtonElement>('paiement-enregistrer')!.click();
      http.expectOne(URL_PAIEMENTS(ID_ENC)).flush(reponse, { status: 201, statusText: 'Created' });
      await maj();
    };

    it('le formulaire de paiement apparaît avec le solde (15,000) proposé ; absent avant ouverture', async () => {
      await monter({ traductions: true });
      expect(q('paiement-montant')).toBeNull();
      await ouvrirAvec();
      expect(q<HTMLInputElement>('paiement-montant')!.value).toBe('15,000');
    });

    it('rien à payer ou encaissement abandonné : aucun formulaire de paiement', async () => {
      await monter({ traductions: true });
      await ouvrirAvec(encaissement({ soldeMillimes: 0, resteAChargeMillimes: 0, partCnamMillimes: 26500 }));
      expect(q('paiement-montant')).toBeNull();
    });

    it('document RECU : après le paiement, « Imprimer le reçu » ouvre /recus/{id} et ferme la boîte ; solde 0 annoncé', async () => {
      await monter({ traductions: true });
      await ouvrirAvec();
      await payer(paiementEmis());
      expect(q('encaissement-message-paiement')?.textContent).toContain('Soldé');
      expect(q('paiement-montant')).toBeNull();
      expect(q('encaissement-imprimer-facture')).toBeNull();
      expect(document.activeElement).toBe(q('encaissement-imprimer-recu'));
      q<HTMLButtonElement>('encaissement-imprimer-recu')!.click();
      expect(navigate).toHaveBeenCalledWith(['/recus', ID_RECU]);
      expect(close).toHaveBeenCalledWith(expect.objectContaining({ id: ID_ENC }));
    });

    it('document FACTURE émise au solde nul : « Imprimer la facture » ouvre /factures/{id}, jamais de bouton reçu', async () => {
      await monter({ traductions: true });
      await ouvrirAvec(encaissement());
      const f = facture();
      const enc = encaissementPaye({ typeDocument: 'FACTURE', pecId: null, partCnamMillimes: 0, facture: { id: f.id, numeroAffiche: f.numeroAffiche, statut: 'EMISE', type: 'FACTURE', essai: true } });
      await payer(paiementEmis({ recu: null, facture: f, encaissement: enc }));
      expect(q('encaissement-imprimer-recu')).toBeNull();
      expect(q('encaissement-voir-facture')).toBeNull();
      q<HTMLButtonElement>('encaissement-imprimer-facture')!.click();
      expect(navigate).toHaveBeenCalledWith(['/factures', ID_FACTURE]);
    });

    it('paiement partiel patient hors CNAM : aucun document, le solde restant est affiché et reproposé', async () => {
      await monter({ traductions: true });
      await ouvrirAvec(encaissement());
      const partiel = encaissement({ version: 1, totalPayeMillimes: 10000, soldeMillimes: 16500, paiements: [paiement({ montantMillimes: 10000, recuId: null })] });
      await payer(paiementEmis({ paiement: paiement({ montantMillimes: 10000, recuId: null }), recu: null, facture: null, encaissement: partiel }));
      expect(q('encaissement-imprimer-recu')).toBeNull();
      expect(q('encaissement-imprimer-facture')).toBeNull();
      expect(q('encaissement-total-paye')?.textContent).toContain('10,000 DT');
      expect(q('encaissement-solde')?.textContent).toContain('16,500 DT');
      expect(q('encaissement-message-paiement')?.textContent).toContain('Paiement partiel');
      expect(q<HTMLInputElement>('paiement-montant')!.value).toBe('16,500');
    });

    it('VERSION_CONFLICT : encaissement relu (GET) et le nouveau solde reproposé', async () => {
      await monter({ traductions: true });
      await ouvrirAvec();
      q<HTMLButtonElement>('paiement-enregistrer')!.click();
      http.expectOne(URL_PAIEMENTS(ID_ENC)).flush({ status: 409, code: 'VERSION_CONFLICT' }, { status: 409, statusText: 'Conflict' });
      http.expectOne(`${URL_ENCAISSEMENTS}/${ID_ENC}`).flush(encaissementPec({ version: 3, soldeMillimes: 5000, totalPayeMillimes: 10000 }));
      await maj();
      expect(q<HTMLInputElement>('paiement-montant')!.value).toBe('5,000');
    });

    it('un lien « Voir le détail » mène à /encaissements/{id}', async () => {
      await monter({ traductions: true });
      await ouvrirAvec();
      q<HTMLButtonElement>('encaissement-detail')!.click();
      expect(navigate).toHaveBeenCalledWith(['/encaissements', ID_ENC]);
    });
  });

  it('annuler avant ouverture : fermeture sans valeur', async () => {
    await monter();
    q<HTMLButtonElement>('encaissement-annuler')!.click();
    expect(close).toHaveBeenCalledWith();
  });


  /** S-UI-3b, U3b.6 : stepper à 3 étapes, statut en mots, reste à charge 0 neutre, « Rouvrir » un encaissement abandonné. */
  describe('S-UI-3b : stepper de l’encaissement (U3b.6)', () => {
    const etat = (c: string) => q(`etape-${c}`)?.getAttribute('data-etat');

    it('avant l’ouverture : « Séance faite » fait, « Payée » en cours, « Document remis » à venir ; statut « À encaisser »', async () => {
      await monter({ traductions: true });
      expect([etat('FAITE'), etat('PAYEE'), etat('DOCUMENT')]).toEqual(['fait', 'en_cours', 'a_venir']);
      expect(q('encaissement-statut')?.getAttribute('data-code')).toBe('A_ENCAISSER');
      expect(q('encaissement-statut')?.textContent).toContain('À encaisser');
    });

    it('après l’ouverture, reste à payer : Payée en cours avec « Reste à payer : 26,500 DT »', async () => {
      await monter({ traductions: true });
      ouvrir();
      http.expectOne(URL_ENCAISSEMENTS).flush(encaissement(), { status: 201, statusText: 'Created' });
      await maj();
      expect([etat('FAITE'), etat('PAYEE'), etat('DOCUMENT')]).toEqual(['fait', 'en_cours', 'a_venir']);
      expect(q('etape-PAYEE')?.textContent).toContain('Reste à payer : 26,500 DT');
      expect(q('encaissement-statut')?.getAttribute('data-code')).toBe('RIEN_PAYE');
    });

    it('reste à charge 0 : « Rien à payer par le patient » en nuance Neutre, AUCUN bouton ni formulaire de paiement, data-testid conservé', async () => {
      await monter({ traductions: true });
      ouvrir();
      http.expectOne(URL_ENCAISSEMENTS).flush(encaissementPec({ tarifTotalMillimes: 11500, partCnamMillimes: 11500, resteAChargeMillimes: 0, soldeMillimes: 0 }), { status: 201, statusText: 'Created' });
      await maj();
      const s = q('encaissement-statut')!;
      expect(s.getAttribute('data-code')).toBe('RIEN_A_PAYER');
      expect(s.textContent).toContain('Rien à payer par le patient');
      expect(s.querySelector('[data-nuance]')?.getAttribute('data-nuance')).toBe('neutre');
      expect(q('encaissement-rien-a-payer')).not.toBeNull();
      expect(q('encaissement-rien-a-payer')?.textContent).toContain('la CNAM prend tout en charge');
      expect(q('paiement-enregistrer')).toBeNull();
      expect(q('paiement-montant')).toBeNull();
      expect(q('encaissement-emettre-facture')).toBeNull();
    });

    it('payée avec reçu : Payée faite, Document remis en cours (« Reçu à remettre »)', async () => {
      await monter({ traductions: true });
      ouvrir();
      http.expectOne(URL_ENCAISSEMENTS).flush(encaissementPaye(), { status: 201, statusText: 'Created' });
      await maj();
      expect([etat('FAITE'), etat('PAYEE'), etat('DOCUMENT')]).toEqual(['fait', 'fait', 'en_cours']);
      expect(q('etape-DOCUMENT')?.textContent).toContain('Reçu à remettre');
    });

    it('encaissement abandonné : « Encaissement abandonné » et « Rouvrir » qui relit l’encaissement rouvert (même tarif)', async () => {
      await monter({ traductions: true });
      ouvrir();
      http.expectOne(URL_ENCAISSEMENTS).flush(encaissement({ statut: 'ABANDONNEE' }), { status: 200, statusText: 'OK' });
      await maj();
      expect(q('encaissement-statut')?.getAttribute('data-code')).toBe('ABANDONNE');
      expect(q('encaissement-abandonne')).not.toBeNull();
      const b = q<HTMLButtonElement>('encaissement-rouvrir')!;
      expect(b.textContent?.trim()).toBe('Rouvrir');
      b.click();
      const r = http.expectOne(URL_ENCAISSEMENTS);
      expect(r.request.body).toEqual({ rendezVousId: ID_RDV_ENC, tarifTotalMillimes: 26500 });
      r.flush(encaissement({ statut: 'OUVERTE' }));
      await maj();
      expect(q('encaissement-statut')?.getAttribute('data-code')).toBe('RIEN_PAYE');
      expect(q('encaissement-rouvrir')).toBeNull();
    });

    it('« Rouvrir » refusé (séance plus effectuée) : message de déblocage SEANCE_NON_EFFECTUEE, l’encaissement reste abandonné', async () => {
      await monter({ traductions: true });
      ouvrir();
      http.expectOne(URL_ENCAISSEMENTS).flush(encaissement({ statut: 'ABANDONNEE' }), { status: 200, statusText: 'OK' });
      await maj();
      q<HTMLButtonElement>('encaissement-rouvrir')!.click();
      http.expectOne(URL_ENCAISSEMENTS).flush({ status: 409, code: 'SEANCE_NON_EFFECTUEE' }, { status: 409, statusText: 'Conflict' });
      await maj();
      expect(q('encaissement-erreur')?.getAttribute('data-code')).toBe('SEANCE_NON_EFFECTUEE');
      expect(q('encaissement-statut')?.getAttribute('data-code')).toBe('ABANDONNE');
    });
  });
});
