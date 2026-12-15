import { Consentement, Patient, PatientResume } from '../core/api/patient.models';

// Données de test FICTIVES (noms inventés, pièces et affiliations manifestement fausses).
export const ID_P1 = '30000000-0000-4000-8000-000000000001';
export const ID_P2 = '30000000-0000-4000-8000-000000000002';

export const resume = (o: Partial<PatientResume> = {}): PatientResume => ({
  id: ID_P1, nom: 'Fictif', prenom: 'Amel', telephone: '00 000 101', dateNaissance: '1990-02-03',
  consentementRecueilli: true, champsManquants: [], ...o,
});

export const CONSENTEMENT: Consentement = {
  id: '31000000-0000-4000-8000-000000000001', versionTexte: '2026-11-BROUILLON', recueilliLe: '2026-11-10T09:00:00Z',
  recueilliParId: '10000000-0000-4000-8000-000000000001', recueilliParNom: 'Kine Demo', retireLe: null,
};

export const patient = (o: Partial<Patient> = {}): Patient => ({
  ...resume(),
  adresse: null, typePiece: 'CIN', numeroPiece: '00000001', numeroAffiliation: null, typeAssure: null,
  pathologie: 'lombalgie (exemple)', medecinPrescripteur: 'Dr Imaginaire', version: 3, consentement: CONSENTEMENT, ...o,
});

/** Corps problem+json d'un 400 par champ. */
export const erreur400 = (...champs: [string, string][]) => ({
  status: 400, code: 'VALIDATION_ERROR', errors: champs.map(([field, code]) => ({ field, code, params: {} })),
});
