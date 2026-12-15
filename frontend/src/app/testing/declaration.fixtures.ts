import { ADeclarer, ADeclarerItem, Declaration, DeclarationResume, LigneDeclaration, PageDeclarations } from '../core/api/declaration.models';

// Données de test FICTIVES de la déclaration CNAM (S7a lot 1, contrat 0.12.0) : bureau « 99 », factures 0001, 0003 et 0004/2026 de 115,000 DT TTC
// (HT 107,477, TVA 7,523), patients inventés, comptes @example.test. Aucune donnée réelle.
export const ID_DECLARATION = '81000000-0000-4000-8000-000000000001';
export const ID_DECLARATION_2 = '81000000-0000-4000-8000-000000000002';
export const URL_DECLARATIONS = '/api/v1/declarations';
export const URL_DECLARATION = (id: string = ID_DECLARATION) => `/api/v1/declarations/${id}`;
export const URL_A_DECLARER = '/api/v1/factures-a-declarer';
export const URL_A_DECLARER_RESUME = '/api/v1/factures-a-declarer/resume';
export const URL_PROPOSEES = (id: string = ID_DECLARATION) => `/api/v1/declarations/${id}/factures-proposees`;
export const URL_AJOUT = (id: string = ID_DECLARATION) => `/api/v1/declarations/${id}/factures`;
export const URL_RETRAIT = (factureId: string, id: string = ID_DECLARATION) => `/api/v1/declarations/${id}/factures/${factureId}/retrait`;
export const URL_CONFIRMATION = (id: string = ID_DECLARATION) => `/api/v1/declarations/${id}/confirmation`;
export const URL_DEPOT = (id: string = ID_DECLARATION) => `/api/v1/declarations/${id}/depot`;
export const URL_CLOTURE = (id: string = ID_DECLARATION) => `/api/v1/declarations/${id}/cloture`;
export const URL_FACTURES_IMPRIMABLES = (id: string = ID_DECLARATION) => `/api/v1/declarations/${id}/factures-imprimables`;
export const URL_MEMOIRES = (id: string = ID_DECLARATION) => `/api/v1/declarations/${id}/memoires-seances`;
export const URL_FICHIER = (id: string = ID_DECLARATION) => `/api/v1/declarations/${id}/fichier`;
export const idFacture = (n: number): string => `82000000-0000-4000-8000-${String(n).padStart(12, '0')}`;

export const ligne = (n: number, o: Partial<LigneDeclaration> = {}): LigneDeclaration => ({
  factureId: idFacture(n), numeroAffiche: `${String(n).padStart(4, '0')}/2026`, dateEmission: '2026-11-20', clientNom: `Patient Fictif ${n}`, pecId: `50000000-0000-4000-8000-${String(n).padStart(12, '0')}`,
  pecCode: `99/2026/${String(n).padStart(4, '0')}`, bureauCnam: '99', nbSeances: 10, datePremiereSeance: '2026-10-01', dateDerniereSeance: '2026-10-28', frequenceParSemaine: 3, totalTtcMillimes: 115000, ...o,
});

export const item = (n: number, o: Partial<ADeclarerItem> = {}): ADeclarerItem => ({ ...ligne(n), ancienneteJours: 12, enAlerte: false, ...o });

/** Brouillon du bureau 99, vide par défaut. */
export const declaration = (o: Partial<Declaration> = {}): Declaration => ({
  id: ID_DECLARATION, code: null, codeAffiche: null, statut: 'BROUILLON', bureauCnam: '99', avertissements: [], creeeLe: '2026-11-25T09:30:00Z', creeParNom: 'Kiné Démo',
  confirmeeLe: null, dateDepot: null, termineeLe: null, resume: { nbFactures: 0, totalTtcMillimes: 0, totalHtMillimes: 0, totalTvaMillimes: 0 }, lignes: [], ...o,
});

/** Brouillon avec les factures 1 et 3 : 2 x 115,000 = 230,000 TTC, 214,954 HT, 15,046 TVA (valeurs du plan, section 11.4). */
export const declarationDeuxFactures = (o: Partial<Declaration> = {}): Declaration =>
  declaration({ resume: { nbFactures: 2, totalTtcMillimes: 230000, totalHtMillimes: 214954, totalTvaMillimes: 15046 }, lignes: [ligne(1), ligne(3)], ...o });

export const resumeDeclaration = (o: Partial<DeclarationResume> = {}): DeclarationResume => ({
  id: ID_DECLARATION, code: null, codeAffiche: null, statut: 'BROUILLON', bureauCnam: '99', creeeLe: '2026-11-25T09:30:00Z', nbFactures: 0, totalTtcMillimes: 0, ...o,
});

export const page = (content: DeclarationResume[]): PageDeclarations => ({ content, page: 0, size: 20, totalElements: content.length });

export const aDeclarer = (o: Partial<ADeclarer> = {}): ADeclarer => ({ seuilJours: 30, modeEssai: false, nbEssaiIgnorees: 0, tronque: false, nbAutreBureau: null, items: [], ...o });

/** Déclaration CONFIRMÉE : code DEC attribué (DEC/11/2026/001), deux factures, 230,000 TTC. */
export const declarationConfirmee = (o: Partial<Declaration> = {}): Declaration =>
  declarationDeuxFactures({ statut: 'CONFIRMEE', code: { annee: 2026, mois: 11, numero: 1 }, codeAffiche: 'DEC/11/2026/001', confirmeeLe: '2026-11-26T10:00:00Z', ...o });
export const declarationDeposee = (o: Partial<Declaration> = {}): Declaration => declarationConfirmee({ statut: 'DEPOSEE', dateDepot: '2026-11-27', ...o });
export const declarationTerminee = (o: Partial<Declaration> = {}): Declaration => declarationDeposee({ statut: 'TERMINEE', termineeLe: '2026-12-02T09:00:00Z', ...o });
