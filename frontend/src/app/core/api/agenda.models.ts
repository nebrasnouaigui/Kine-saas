// Types alignés à la main sur docs/architecture/openapi.yaml v0.5.0 (tags agenda et cabinet, partie S3), ADR-011.
import { Probleme } from './models';
import { PatientResume } from './patient.models';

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
  tauxTvaBp?: number;
  tarifSeanceDefautMillimes?: number | null;
}

export interface ModifierParametresCabinet {
  dureeSeanceDefautMinutes?: number | null;
}

export interface RendezVous {
  id: string;
  serieId?: string | null;
  patient: PatientResume;
  praticien: PraticienResume;
  debut: string;
  fin: string;
  dureeMinutes: number;
  statut: StatutRendezVous | (string & {});
  version: number;
}

export interface ModifierRendezVous {
  debut?: string;
  dureeMinutes?: number;
  praticienId?: string;
  version: number;
}

export interface ChangerStatut {
  statut: StatutRendezVous;
  version: number;
}

export interface SerieRequest {
  patientId: string;
  praticienId?: string;
  nombre: number;
  joursSemaine: JourSemaine[];
  /** Heure locale du cabinet, HH:mm. */
  heureDebut: string;
  dureeMinutes?: number;
  /** yyyy-MM-dd. */
  dateDebut: string;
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
}

export interface SerieCreee {
  serieId: string;
  dureeMinutes: number;
  rendezVous: RendezVous[];
  datesSautees?: Occurrence[];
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
