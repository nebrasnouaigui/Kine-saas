// Types alignés à la main sur docs/architecture/openapi.yaml v0.7.0 (tags agenda, cabinet et pec), ADR-011.
import { Probleme } from './models';
import type { StatutAccord } from './pec.models';

export const STATUTS_RDV = ['PLANIFIE', 'EFFECTUE', 'ABSENT', 'ANNULE'] as const;
/** Un statut inconnu (futur serveur) est toléré à l'affichage. */
export type StatutRendezVous = (typeof STATUTS_RDV)[number];

export const JOURS_SEMAINE = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'] as const;
export type JourSemaine = (typeof JOURS_SEMAINE)[number];

/** Bornes de durée (contrat : 5 à 480 minutes) ; le serveur reste l'arbitre. */
export const DUREE_MIN = 5;
export const DUREE_MAX = 480;
export const NOMBRE_MIN = 1;
export const NOMBRE_MAX = 30;

export interface PraticienResume {
  id: string;
  nom: string;
  prenom: string | null;
}

export interface ParametresCabinet {
  /** Fuseau IANA du cabinet (lecture seule). */
  fuseau: string;
  dureeSeanceDefautMinutes: number;
  /** S6a : points de base (700 = 7 %), 700 par défaut. NON validé par un comptable. */
  tauxTvaBp?: number;
  /** S6a : millimes ; nul = saisi à chaque encaissement. */
  tarifSeanceDefautMillimes?: number | null;
  identifiantFiscal?: string | null;
  adresse?: string | null;
  /** Lecture seule : faux = mode essai (factures sans valeur fiscale, numéros E-0001/2026). Seul l'exploitant peut le lever. */
  facturationReelle?: boolean;
  /** S7a : seuil d'alerte « à déclarer » en jours (1 à 365, défaut 30). Absent d'un serveur plus ancien. */
  seuilAlerteDeclarationJours?: number;
}

/** Champs absents ou nuls = inchangés (contrat). */
export interface ModifierParametresCabinet {
  dureeSeanceDefautMinutes?: number | null;
  tauxTvaBp?: number | null;
  tarifSeanceDefautMillimes?: number | null;
  identifiantFiscal?: string | null;
  adresse?: string | null;
  seuilAlerteDeclarationJours?: number | null;
}

/** Référence minimale d'un patient (D-26) : ni téléphone ni date de naissance. Nom et prénom vides = patient archivé ou indisponible. */
export interface PatientRef {
  id: string;
  nom: string;
  prenom: string;
  consentementRecueilli: boolean;
}

/** Résumé de la PEC d'un rendez-vous (pastille de l'agenda) ; absent ou nul sans PEC. */
export interface ResumePec {
  id: string;
  code: string;
  statutAccord: StatutAccord | (string & {});
  /** Nul tant que l'accord est EN_ATTENTE. */
  restantes?: number | null;
  alerte: boolean;
}

/**
 * État de paiement d'une séance pour l'agenda (contrat 0.10.0, D-120). Les valeurs de `statut` sont celles de `PaiementSeance` (core/statuts) : il est passé tel quel au module de statuts.
 * Ne contient QUE le statut et le solde (jamais de mode ni de détail de paiement).
 */
export interface EncaissementSeance {
  statut: 'AUCUN' | 'PARTIEL' | 'SOLDE' | (string & {});
  /** Solde restant en millimes entiers, jamais négatif. */
  soldeMillimes: number;
}

export interface RendezVous {
  id: string;
  serieId?: string | null;
  patient: PatientRef;
  praticien: PraticienResume;
  debut: string;
  fin: string;
  dureeMinutes: number;
  statut: StatutRendezVous | (string & {});
  pec?: ResumePec | null;
  /** Séance EFFECTUE marquée hors accord après confirmation ; toujours faux sans PEC. */
  horsAccord: boolean;
  version: number;
  /**
   * Paiement de la séance : la clé est toujours présente côté serveur, valeur nulle sans créance ouverte (séance non effectuée, sans créance, abandonnée) ;
   * un client tolère aussi l'absence (anciens mocks, autres réponses).
   */
  encaissement?: EncaissementSeance | null;
}

export interface ModifierRendezVous {
  debut?: string;
  dureeMinutes?: number;
  praticienId?: string;
  version: number;
}

export interface ChangerStatut {
  statut: StatutRendezVous;
  /** Rejoue la requête après un 409 HORS_ACCORD_CONFIRMATION_REQUISE. */
  confirmerHorsAccord?: boolean;
  version: number;
}

/** PUT /rendez-vous/{id}/pec : pecId nul détache. */
export interface RattacherRendezVous {
  pecId: string | null;
  confirmerHorsAccord?: boolean;
  version: number;
}

/** GET /series?patientId= : série d'un patient avec ses comptes (choix de la série à rattacher, S4-19). */
export interface SerieResume {
  id: string;
  praticien: PraticienResume;
  nombre: number;
  dureeMinutes: number;
  dateDebut: string;
  pecId?: string | null;
  nbRendezVous: number;
  nbEffectues: number;
  nbSansPec: number;
}

export interface SerieRequest {
  patientId: string;
  praticienId?: string;
  /** PEC du même patient (facultatif) ; ignorée par la simulation. */
  pecId?: string;
  nombre: number;
  joursSemaine: JourSemaine[];
  /** Heure locale du cabinet, HH:mm. */
  heureDebut: string;
  dureeMinutes?: number;
  /** yyyy-MM-dd. */
  dateDebut: string;
  /** Faux = les jours fériés du cabinet sont ignorés pour cette série (un rendez-vous isolé est une série de 1). Défaut serveur : vrai. */
  sauterJoursFeries?: boolean;
}

export type SurConflit = 'REFUSER' | 'SAUTER';

export interface SerieCreation extends SerieRequest {
  surConflit?: SurConflit;
}

export interface Occurrence {
  debut: string;
  fin: string;
  conflit?: boolean;
}

export interface SimulationSerie {
  praticien?: PraticienResume;
  dureeMinutes: number;
  occurrences: Occurrence[];
  nombreConflits: number;
  /** Jours fériés du cabinet sautés (S3b) ; vide si aucun. Ce ne sont pas des conflits. */
  joursFeriesSautes: JourFerieSaute[];
}

export interface SerieCreee {
  serieId: string;
  dureeMinutes: number;
  rendezVous: RendezVous[];
  datesSautees?: Occurrence[];
  joursFeriesSautes: JourFerieSaute[];
}

/** 409 CRENEAU_OCCUPE : `conflits` à la racine du problem+json (ProblemeConflits). */
export interface ProblemeConflits extends Probleme {
  conflits?: Occurrence[];
}

export interface FiltreAgenda {
  from: string;
  to: string;
  praticienId?: string;
}

/** Jour férié du cabinet (S3b) : `jour` est une date locale yyyy-MM-dd, `libelle` 1 à 80 caractères. */
export interface JourFerie {
  id: string;
  jour: string;
  libelle: string;
}

export interface JourFerieEcriture {
  jour: string;
  libelle: string;
}

export interface JourFerieSaute {
  jour: string;
  libelle: string;
}

export const LIBELLE_FERIE_MAX = 80;
