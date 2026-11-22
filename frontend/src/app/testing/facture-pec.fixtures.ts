import { FacturationPec } from '../core/api/facture-pec.models';
import { MemoireSeances } from '../core/api/memoire.models';
import { ID_PEC } from './pec.fixtures';

// Données de test FICTIVES de S6b (contrat 0.9.0) : patient inventé, jeu du plan (10 séances à 11,500 DT = 115,000 TTC, TVA 7 %).
export const URL_MEMOIRE = (id: string = ID_PEC) => `/api/v1/pec/${id}/memoire-seances`;
export const URL_FACTURATION = (id: string = ID_PEC) => `/api/v1/pec/${id}/facturation`;

const PATIENT = { id: '30000000-0000-4000-8000-000000000001', nom: 'Fictif', prenom: 'Amel' };
export const JOURS_SEANCES = ['2026-11-02', '2026-11-04', '2026-11-06', '2026-11-09', '2026-11-11', '2026-11-13', '2026-11-16', '2026-11-18', '2026-11-20', '2026-11-23'];

export const memoire = (o: Partial<MemoireSeances> = {}): MemoireSeances => ({
  patient: PATIENT, pecCode: '13/2026/0001', praticienNom: 'Kiné Démo', cabinetNom: 'Cabinet fictif', dateEdition: '2026-11-24',
  seances: JOURS_SEANCES, nbSeances: 10, premiereSeance: '2026-11-02', derniereSeance: '2026-11-23', frequenceParSemaine: 3, nbHorsAccordNonInclues: 0, ...o,
});

export const facturation = (o: Partial<FacturationPec> = {}): FacturationPec => ({
  pecId: ID_PEC, patient: PATIENT, pecCode: '13/2026/0001', praticienNom: 'Kiné Démo', base: 'PART_CNAM', generable: false, refus: 'PEC_NON_CONFIRMEE',
  factureActive: null, tarifCnamMillimes: 11500,
  seancesFacturables: JOURS_SEANCES.map((d, i) => ({ rendezVousId: `70000000-0000-4000-8000-${String(i + 1).padStart(12, '0')}`, dateSeance: d, montantTtcMillimes: 11500 })),
  seancesNonFacturables: [], totalTtcMillimes: 115000, totalHtMillimes: 107477, totalTvaMillimes: 7523, tauxTvaBp: 700,
  faites: 10, planifiees: 0, restantes: 0, signaux: [], ...o,
});
