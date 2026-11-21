import { PraticienResume } from '../core/api/agenda.models';
import { Compteurs, Pec, PecPreSaisie, PecResume } from '../core/api/pec.models';
import { CentreCnam } from '../core/api/referentiel.models';
import { PRATICIEN_1 } from './agenda.fixtures';
import { ID_P1 } from './patients.fixtures';

// Données de test FICTIVES de la PEC (S4) : codes de démonstration, n° d'assuré fictifs 9900xxxx.
export const ID_PEC = '50000000-0000-4000-8000-000000000001';
export const ID_PEC_2 = '50000000-0000-4000-8000-000000000002';
export const URL_PEC = '/api/v1/pec';
export const URL_CENTRES = '/api/v1/referentiels/centres-cnam';

export const CENTRES: CentreCnam[] = [
  { code: '12', nom: 'Manouba', codePostal: '2086', actif: true },
  { code: '13', nom: 'Ben Arous', codePostal: '2013', actif: true },
  { code: '25', nom: 'Béja', codePostal: '9000', actif: true },
  { code: '46', nom: 'Sousse', codePostal: '4000', actif: true },
  { code: '67', nom: 'Gabes', codePostal: '6001', actif: true },
  { code: '70', nom: 'Médenine', codePostal: '4100', actif: false },
];

export const compteurs = (o: Partial<Compteurs> = {}): Compteurs => ({
  prescrites: 10, autorisees: 8, faites: 3, horsAccord: 0, planifiees: 4, restantes: 5, aPlanifier: 1, depassement: 0, alerte: false, ...o,
});

export const pec = (o: Partial<Pec> = {}): Pec => ({
  id: ID_PEC, version: 2, patient: { id: ID_P1, nom: 'Fictif', prenom: 'Amel', consentementRecueilli: true },
  responsable: PRATICIEN_1 as PraticienResume, bureauCnam: '13', bureauCnamNom: 'Ben Arous', annee: 2026, numeroOrdre: 1, code: '13/2026/0001',
  qualite: 'ASSURE', affiliationRacine: '99000001', affiliationCle: '12', nomAssure: null, nbPrescrites: 10, nbAutorisees: 8,
  statutAccord: 'REDUITE', statutCycle: 'BROUILLON', tarifCnamMillimes: 11500, frequenceParSemaine: 3, referenceOrdonnance: 'ORD-FICTIVE-1',
  compteurs: compteurs(), premiereSeance: '2026-11-02', derniereSeance: '2026-11-18', champsManquantsPourConfirmer: [], avertissements: [],
  createdAt: '2026-11-01T09:00:00Z', ...o,
});

export const resumePec = (o: Partial<PecResume> = {}): PecResume => ({
  id: ID_PEC, patientId: ID_P1, code: '13/2026/0001', bureauCnam: '13', bureauCnamNom: 'Ben Arous', statutAccord: 'REDUITE', statutCycle: 'BROUILLON', compteurs: compteurs(), ...o,
});

export const preSaisie = (o: Partial<PecPreSaisie> = {}): PecPreSaisie => ({
  patient: { id: ID_P1, nom: 'Fictif', prenom: 'Amel', consentementRecueilli: true }, typeAssure: 'ASSURE_PRINCIPAL', qualiteSuggeree: 'ASSURE',
  affiliationRacine: '99000001', affiliationCle: '12', responsableParDefaut: PRATICIEN_1, ...o,
});

export const page = <T>(content: T[]) => ({ content, page: 0, size: 100, totalElements: content.length });
