// Types alignés à la main sur docs/architecture/openapi.yaml v0.6.0 (tag pec, S4), ADR-011.
import type { PatientRef, PraticienResume } from './agenda.models';
import { Probleme } from './models';
import { TypeAssure } from './patient.models';

export const STATUTS_ACCORD = ['EN_ATTENTE', 'ACCORDEE', 'REDUITE', 'REFUSEE'] as const;
/** Un statut inconnu (futur serveur) est toléré à l'affichage. */
export type StatutAccord = (typeof STATUTS_ACCORD)[number];

/** Suivi interne (BROUILLON, CONFIRMEE) ; DEPOSEE et REMBOURSEE ne sont jamais posés par S4 (S7a) mais peuvent être lus. */
export const STATUTS_CYCLE = ['BROUILLON', 'CONFIRMEE', 'DEPOSEE', 'REMBOURSEE'] as const;
export type StatutCycle = (typeof STATUTS_CYCLE)[number];

export const QUALITES_PEC = ['ASSURE', 'CONJOINT', 'AUTRE'] as const;
export type QualitePec = (typeof QUALITES_PEC)[number];

export type DecisionAccord = 'ACCORDEE' | 'REFUSEE' | 'EN_ATTENTE';
export const DECISIONS_ACCORD: readonly DecisionAccord[] = ['ACCORDEE', 'REFUSEE', 'EN_ATTENTE'];

export type AvertissementPec = 'BUREAU_CNAM_INCONNU' | (string & {});

/** Le seuil d'alerte (restantes <= 2) est unique côté serveur : le client lit `alerte`, il ne recalcule jamais. */
export interface Compteurs {
  prescrites: number;
  autorisees: number;
  faites: number;
  horsAccord: number;
  planifiees: number;
  restantes?: number | null;
  aPlanifier?: number | null;
  depassement: number;
  alerte: boolean;
}

/** Champs modifiables d'une PEC (en CONFIRMEE : seuls frequenceParSemaine et referenceOrdonnance). */
export interface PecEcriture {
  responsableId?: string;
  bureauCnam?: string;
  annee?: number;
  numeroOrdre?: number;
  qualite?: QualitePec | null;
  affiliationRacine?: string | null;
  affiliationCle?: string | null;
  nomAssure?: string | null;
  nbPrescrites?: number;
  tarifCnamMillimes?: number | null;
  frequenceParSemaine?: number | null;
  referenceOrdonnance?: string | null;
}

export interface PecCreation extends PecEcriture {
  patientId: string;
  bureauCnam: string;
  annee: number;
  numeroOrdre: number;
  nbPrescrites: number;
}

export interface PecModification extends PecEcriture {
  version: number;
}

export interface AccordRequest {
  decision: DecisionAccord;
  /** Obligatoire pour ACCORDEE (1 à 200), ignoré sinon. */
  nbAutorisees?: number | null;
  version: number;
}

/** Résumé de liste : sans n° d'assuré, racine, clé ni nom de l'assuré. */
export interface PecResume {
  id: string;
  patientId: string;
  /** bureau/année/n° d'ordre sur 4 chiffres. */
  code: string;
  bureauCnam: string;
  bureauCnamNom?: string | null;
  statutAccord: StatutAccord | (string & {});
  statutCycle: StatutCycle | (string & {});
  compteurs: Compteurs;
}

export interface Pec {
  id: string;
  version: number;
  patient: PatientRef;
  responsable: PraticienResume;
  bureauCnam: string;
  /** Nul si le code est absent du référentiel : l'écran affiche alors « 99 (bureau inconnu) ». */
  bureauCnamNom?: string | null;
  annee: number;
  numeroOrdre: number;
  code: string;
  qualite?: QualitePec | null;
  affiliationRacine?: string | null;
  affiliationCle?: string | null;
  nomAssure?: string | null;
  nbPrescrites: number;
  nbAutorisees: number;
  statutAccord: StatutAccord | (string & {});
  statutCycle: StatutCycle | (string & {});
  tarifCnamMillimes?: number | null;
  frequenceParSemaine?: number | null;
  referenceOrdonnance?: string | null;
  compteurs: Compteurs;
  premiereSeance?: string | null;
  derniereSeance?: string | null;
  champsManquantsPourConfirmer?: string[];
  avertissements: AvertissementPec[];
  createdAt: string;
}

export interface PagePecResume {
  content: PecResume[];
  page: number;
  size: number;
  totalElements: number;
}

export interface PecPreSaisie {
  patient: PatientRef;
  typeAssure?: TypeAssure | null;
  /** ASSURE seulement pour un assuré principal. */
  qualiteSuggeree?: QualitePec | null;
  affiliationRacine?: string | null;
  affiliationCle?: string | null;
  responsableParDefaut?: PraticienResume | null;
}

export interface RattacherSerie {
  serieId: string;
  confirmerHorsAccord?: boolean;
}

/** 409 PEC_INCOMPLETE / PEC_FIGEE : noms de champs de PecEcriture. */
export interface ProblemePec extends Probleme {
  champsManquants?: string[];
}

/** 409 HORS_ACCORD_CONFIRMATION_REQUISE : nombre de séances qui deviendraient hors accord. */
export interface ProblemeHorsAccord extends Probleme {
  nbHorsAccord?: number;
}

/** Une PEC DEPOSEE ou REMBOURSEE est verrouillée (posée par S7a, jamais par S4). */
export const pecVerrouillee = (statutCycle: string): boolean => statutCycle === 'DEPOSEE' || statutCycle === 'REMBOURSEE';

/** Tarif en millimes (1 DT = 1000 millimes) : saisie et affichage en DT. */
export const millimesVersDt = (m: number | null | undefined): number | null => (m === null || m === undefined ? null : m / 1000);
export const dtVersMillimes = (dt: number): number => Math.round(dt * 1000);

/** « 11,500 DT » : montant en millimes affiché en dinars avec 3 décimales. */
export const formaterDt = (m: number | null | undefined): string => (m === null || m === undefined ? '-' : `${(m / 1000).toFixed(3).replace('.', ',')} DT`);
