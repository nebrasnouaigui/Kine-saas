import { FacturationPec, FacturePec } from '../core/api/facture-pec.models';
import { MemoireSeances } from '../core/api/memoire.models';
import { ID_PEC } from './pec.fixtures';

// Données de test FICTIVES de S6b (contrat 0.9.0) : patient inventé, jeu du plan (10 séances à 11,500 DT = 115,000 TTC, TVA 7 %).
export const URL_MEMOIRE = (id: string = ID_PEC) => `/api/v1/pec/${id}/memoire-seances`;
export const URL_FACTURATION = (id: string = ID_PEC) => `/api/v1/pec/${id}/facturation`;
export const URL_GENERER = (id: string = ID_PEC) => `/api/v1/pec/${id}/facture`;
export const ID_FACTURE_PEC = '62000000-0000-4000-8000-000000000001';
export const ID_AVOIR_PEC = '62000000-0000-4000-8000-000000000002';
export const URL_FACTURE_PEC = (id: string = ID_FACTURE_PEC) => `/api/v1/factures-pec/${id}`;
export const URL_AVOIR_PEC = (id: string = ID_FACTURE_PEC) => `/api/v1/factures-pec/${id}/avoir`;

const PATIENT = { id: '30000000-0000-4000-8000-000000000001', nom: 'Fictif', prenom: 'Amel' };
export const JOURS_SEANCES = ['2026-11-02', '2026-11-04', '2026-11-06', '2026-11-09', '2026-11-11', '2026-11-13', '2026-11-16', '2026-11-18', '2026-11-20', '2026-11-23'];

export const memoire = (o: Partial<MemoireSeances> = {}): MemoireSeances => ({
  patient: PATIENT, pecCode: '13/2026/0001', praticienNom: 'Kiné Démo', cabinetNom: 'Cabinet fictif', dateEdition: '2026-11-24',
  seances: JOURS_SEANCES, nbSeances: 10, premiereSeance: '2026-11-02', derniereSeance: '2026-11-23', frequenceParSemaine: 3, nbHorsAccordNonInclues: 0, ...o,
});

export const facturation = (o: Partial<FacturationPec> = {}): FacturationPec => ({
  pecId: ID_PEC, patient: PATIENT, pecCode: '13/2026/0001', praticienNom: 'Kiné Démo', base: 'PART_CNAM', essai: true, generable: false, refus: 'PEC_NON_CONFIRMEE',
  factureActive: null, tarifCnamMillimes: 11500,
  seancesFacturables: JOURS_SEANCES.map((d, i) => ({ rendezVousId: `70000000-0000-4000-8000-${String(i + 1).padStart(12, '0')}`, dateSeance: d, montantTtcMillimes: 11500 })),
  seancesNonFacturables: [], totalTtcMillimes: 115000, totalHtMillimes: 107477, totalTvaMillimes: 7523, tauxTvaBp: 700,
  faites: 10, planifiees: 0, restantes: 0, signaux: [], ...o,
});

/** Facture PEC d'essai du jeu du plan : 10 séances, 115,000 TTC / 107,477 HT / 7,523 TVA à 7 %, numéro E-0001/2026. */
export const facturePec = (o: Partial<FacturePec> = {}): FacturePec => ({
  id: ID_FACTURE_PEC, type: 'FACTURE', essai: true, annee: 2026, numero: 1, numeroAffiche: 'E-0001/2026', statut: 'EMISE', dateEmission: '2026-11-24',
  pecId: ID_PEC, pecCode: '13/2026/0001', patientId: PATIENT.id, clientNom: 'Amel Fictif', praticienNom: 'Kiné Démo', base: 'PART_CNAM', nbSeances: 10,
  datePremiereSeance: '2026-11-02', dateDerniereSeance: '2026-11-23', tauxTvaBp: 700, totalTtcMillimes: 115000, totalHtMillimes: 107477, totalTvaMillimes: 7523,
  lignes: facturation().seancesFacturables, emetteurNom: 'Cabinet fictif', emetteurIdentifiantFiscal: null, emetteurAdresse: null,
  factureOrigineId: null, factureOrigineNumeroAffiche: null, motifAvoir: null, ...o,
});

/** Avoir de la facture précédente : montants opposés, aucune ligne, numéro propre dans la même suite. */
export const avoirPec = (o: Partial<FacturePec> = {}): FacturePec =>
  facturePec({
    id: ID_AVOIR_PEC, type: 'AVOIR', numero: 2, numeroAffiche: 'E-0002/2026', totalTtcMillimes: -115000, totalHtMillimes: -107477, totalTvaMillimes: -7523, lignes: [],
    factureOrigineId: ID_FACTURE_PEC, factureOrigineNumeroAffiche: 'E-0001/2026', motifAvoir: 'ERREUR_MONTANT', ...o,
  });
