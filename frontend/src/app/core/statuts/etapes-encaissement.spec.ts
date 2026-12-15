import { describe, expect, it } from 'vitest';
import { etapesEncaissement } from './etapes-encaissement';

const e = (o: object) => etapesEncaissement({ statut: 'OUVERTE', resteAChargeMillimes: 15000, soldeMillimes: 15000, totalPayeMillimes: 0, typeDocument: 'FACTURE', ...o });
const etats = (v: ReturnType<typeof e>) => v.etapes.map((x) => `${x.code}:${x.etat}`);

/** U3b.6, T6 : 3 étapes « Séance faite », « Payée », « Document remis » ; un seul principal par cas. */
describe('etapes-encaissement (U3b.6)', () => {
  it('trois étapes dans l’ordre', () => {
    const v = e({});
    expect(v.etapes.map((x) => x.code)).toEqual(['FAITE', 'PAYEE', 'DOCUMENT']);
    expect(v.etapes.map((x) => x.libelleCle)).toEqual(['encaissement.etapes.FAITE', 'encaissement.etapes.PAYEE', 'encaissement.etapes.DOCUMENT']);
  });

  it('séance faite sans créance ouverte : principal « Encaisser »', () => {
    const v = e({ ouvert: false });
    expect(etats(v)).toEqual(['FAITE:fait', 'PAYEE:en_cours', 'DOCUMENT:a_venir']);
    expect(v.action).toBe('ENCAISSER');
    expect(v.statut.code).toBe('A_ENCAISSER');
  });

  it('reste à payer, rien payé : Payée en cours, « Reste à payer : 15,000 DT », principal « Encaisser »', () => {
    const v = e({});
    expect(etats(v)).toEqual(['FAITE:fait', 'PAYEE:en_cours', 'DOCUMENT:a_venir']);
    expect(v.action).toBe('ENCAISSER');
    expect(v.etapes[1].detailCle).toBe('encaissement.etapes.resteAPayer');
    expect(v.etapes[1].parametres).toEqual({ montant: '15,000 DT' });
  });

  it('paiement partiel : principal « Encaisser le reste », le reste est le SOLDE', () => {
    const v = e({ soldeMillimes: 5000, totalPayeMillimes: 10000 });
    expect(v.action).toBe('ENCAISSER_RESTE');
    expect(v.etapes[1].parametres).toEqual({ montant: '5,000 DT' });
  });

  it('paiement annulé, rien de payé : on encaisse de nouveau (principal « Encaisser »)', () => {
    const v = e({ dernierPaiementAnnule: true });
    expect(v.statut.code).toBe('PAIEMENT_ANNULE');
    expect(v.action).toBe('ENCAISSER');
  });

  it('payée, document facture : Document remis en cours (« Facture à remettre »), principal « Remettre la facture »', () => {
    const v = e({ soldeMillimes: 0, totalPayeMillimes: 15000 });
    expect(etats(v)).toEqual(['FAITE:fait', 'PAYEE:fait', 'DOCUMENT:en_cours']);
    expect(v.action).toBe('REMETTRE_FACTURE');
    expect(v.etapes[2].detailCle).toBe('encaissement.etapes.factureARemettre');
  });

  it('payée, document reçu (PEC) : « Reçu à remettre », principal « Imprimer le reçu »', () => {
    const v = e({ soldeMillimes: 0, totalPayeMillimes: 15000, typeDocument: 'RECU' });
    expect(etats(v)).toEqual(['FAITE:fait', 'PAYEE:fait', 'DOCUMENT:en_cours']);
    expect(v.action).toBe('IMPRIMER_RECU');
    expect(v.etapes[2].detailCle).toBe('encaissement.etapes.recuARemettre');
  });

  it('encaissement abandonné : « Encaissement abandonné » et principal « Rouvrir »', () => {
    const v = e({ statut: 'ABANDONNEE' });
    expect(v.statut.code).toBe('ABANDONNE');
    expect(etats(v)).toEqual(['FAITE:fait', 'PAYEE:a_venir', 'DOCUMENT:a_venir']);
    expect(v.action).toBe('ROUVRIR');
  });

  it('reste à charge 0 : « Rien à payer par le patient » (Neutre), AUCUN bouton de paiement, texte « la CNAM prend tout en charge »', () => {
    const v = e({ resteAChargeMillimes: 0, soldeMillimes: 0 });
    expect(v.statut.code).toBe('RIEN_A_PAYER');
    expect(v.statut.nuance).toBe('neutre');
    expect(v.action).toBe('AUCUNE');
    expect(etats(v)).toEqual(['FAITE:fait', 'PAYEE:a_venir', 'DOCUMENT:a_venir']);
    expect(v.texteCle).toBe('encaissement.etapes.rienAPayerTexte');
  });

  it('seule l’action « encaisser » demande un solde : jamais « Encaisser » avec un solde nul', () => {
    for (const o of [{ soldeMillimes: 0, totalPayeMillimes: 15000 }, { resteAChargeMillimes: 0, soldeMillimes: 0 }, { statut: 'ABANDONNEE' }]) {
      expect(['ENCAISSER', 'ENCAISSER_RESTE']).not.toContain(e(o).action);
    }
  });
});
