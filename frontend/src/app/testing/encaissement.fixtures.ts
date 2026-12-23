import { Caisse, Encaissement, Paiement, PaiementEmis, Recu } from '../core/api/encaissement.models';
import { Facture } from '../core/api/facture.models';

// Données de test FICTIVES de l'encaissement et de la facture (S6a). Montants en millimes entiers.
export const ID_ENC = '60000000-0000-4000-8000-000000000001';
export const ID_FACTURE = '61000000-0000-4000-8000-000000000001';
export const ID_AVOIR = '61000000-0000-4000-8000-000000000002';
export const ID_RDV_ENC = '40000000-0000-4000-8000-000000000001';
export const ID_PATIENT_ENC = '30000000-0000-4000-8000-000000000001';
export const ID_PEC_ENC = '50000000-0000-4000-8000-000000000001';

export const URL_ENCAISSEMENTS = '/api/v1/encaissements';
export const URL_FACTURE = (id: string): string => `/api/v1/factures/${id}`;

/** Séance hors CNAM de 26,500 DT : reste à charge = tarif complet, document FACTURE. */
export const encaissement = (o: Partial<Encaissement> = {}): Encaissement => ({
  id: ID_ENC, version: 0, rendezVousId: ID_RDV_ENC, patient: { id: ID_PATIENT_ENC, nom: 'Fictif', prenom: 'Amel' },
  pecId: null, horsAccord: false, debutSeance: '2026-12-07T08:00:00Z', tarifTotalMillimes: 26500, partCnamMillimes: 0, resteAChargeMillimes: 26500,
  totalPayeMillimes: 0, soldeMillimes: 26500, statut: 'OUVERTE', typeDocument: 'FACTURE', facture: null, regularisation: { requise: false, motif: null },
  paiements: [], avertissements: [], ...o,
});

/** Séance avec PEC : tarif 26,500 DT, part CNAM 11,500 DT, reste 15,000 DT, document RECU. */
export const encaissementPec = (o: Partial<Encaissement> = {}): Encaissement =>
  encaissement({ pecId: ID_PEC_ENC, partCnamMillimes: 11500, resteAChargeMillimes: 15000, soldeMillimes: 15000, typeDocument: 'RECU', ...o });

/** Facture hors CNAM de 26,500 DT TTC au taux de 7 % : HT 24,766, TVA 1,734 (CalculFacture du plan, 3.1). Mode essai par défaut. */
export const facture = (o: Partial<Facture> = {}): Facture => ({
  id: ID_FACTURE, type: 'FACTURE', statut: 'EMISE', essai: true, encaissementId: ID_ENC, patientId: ID_PATIENT_ENC, annee: 2026, numero: 1, numeroAffiche: 'E-0001/2026',
  dateEmission: '2026-12-07', datePrestation: '2026-12-07', clientNom: 'Amel Fictif',
  emetteurNom: 'Cabinet Démo (fictif)', emetteurAdresse: '1 rue Fictive, 1000 Tunis', emetteurIdentifiantFiscal: '0000000/X/A/M/000',
  totalHtMillimes: 24766, totalTvaMillimes: 1734, totalTtcMillimes: 26500, tauxTvaBp: 700, motifAvoir: null, factureOrigineId: null, ...o,
});

/** Avoir de la facture ci-dessus : montants opposés, son propre numéro. */
export const avoir = (o: Partial<Facture> = {}): Facture =>
  facture({
    id: ID_AVOIR, type: 'AVOIR', numero: 2, numeroAffiche: 'E-0002/2026', totalHtMillimes: -24766, totalTvaMillimes: -1734, totalTtcMillimes: -26500,
    motifAvoir: 'ERREUR_MONTANT', factureOrigineId: ID_FACTURE, ...o,
  });

export const ID_PAIEMENT = '62000000-0000-4000-8000-000000000001';
export const ID_PAIEMENT_ANNUL = '62000000-0000-4000-8000-000000000002';
export const ID_RECU = '63000000-0000-4000-8000-000000000001';
export const URL_PAIEMENTS = (idEnc: string): string => `/api/v1/encaissements/${idEnc}/paiements`;
export const URL_ANNULATION = (id: string): string => `/api/v1/paiements/${id}/annulation`;
export const URL_RECU = (id: string): string => `/api/v1/recus/${id}`;

export const paiement = (o: Partial<Paiement> = {}): Paiement => ({
  id: ID_PAIEMENT, type: 'PAIEMENT', montantMillimes: 15000, mode: 'ESPECES', datePaiement: '2026-12-07', annulePaiementId: null, recuId: ID_RECU,
  createdAt: '2026-12-07T09:00:00Z', ...o,
});
export const annulation = (o: Partial<Paiement> = {}): Paiement =>
  paiement({ id: ID_PAIEMENT_ANNUL, type: 'ANNULATION', annulePaiementId: ID_PAIEMENT, recuId: null, createdAt: '2026-12-07T10:00:00Z', ...o });

/** Reçu de 15,000 DT (patient avec PEC). */
export const recu = (o: Partial<Recu> = {}): Recu => ({
  id: ID_RECU, annee: 2026, numero: 1, numeroAffiche: 'R-0001/2026', statut: 'EMIS', patient: { id: ID_PATIENT_ENC, nom: 'Fictif', prenom: 'Amel' },
  debutSeance: '2026-12-07T08:00:00Z', montantMillimes: 15000, mode: 'ESPECES', datePaiement: '2026-12-07', mentionCle: 'recu.mention', ...o,
});

/** Encaissement avec PEC payé en totalité (15,000 DT espèces). */
export const encaissementPaye = (o: Partial<Encaissement> = {}): Encaissement =>
  encaissementPec({ version: 1, totalPayeMillimes: 15000, soldeMillimes: 0, paiements: [paiement()], ...o });

export const paiementEmis = (o: Partial<PaiementEmis> = {}): PaiementEmis => ({ paiement: paiement(), recu: recu(), facture: null, encaissement: encaissementPaye(), ...o });

export const caisse = (o: Partial<Caisse> = {}): Caisse => ({
  date: '2026-12-07', totauxParMode: { ESPECES: 15000, CHEQUE: 0, VIREMENT: 0 }, totalGeneralMillimes: 15000,
  lignes: [{ paiement: paiement(), patient: { id: ID_PATIENT_ENC, nom: 'Fictif', prenom: 'Amel' } }], ...o,
});
