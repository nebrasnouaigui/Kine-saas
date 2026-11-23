// Types alignés à la main sur docs/architecture/openapi.yaml v0.9.0 (tag facturation-pec, schéma FacturationPec ; extrait normatif du plan S6b, section 5), ADR-011.
import type { FactureRef, PatientNom, StatutDocument, TypeFacture } from './encaissement.models';
import type { MotifAvoir } from './facture.models';

export const BASES_FACTURATION = ['PART_CNAM', 'TOTAL'] as const;
export type BaseFacturation = (typeof BASES_FACTURATION)[number];

/** Raison pour laquelle une séance EFFECTUE n'est pas dans la facture (une seule raison par séance, HORS_ACCORD d'abord). */
export const RAISONS_NON_FACTURABLES = ['HORS_ACCORD', 'AU_DELA_ACCORD', 'ENCAISSEE_HORS_CNAM'] as const;
export type RaisonNonFacturable = (typeof RAISONS_NON_FACTURABLES)[number];

/** Motifs de refus de génération (409 du contrat) : le serveur reste l'autorité, le client ne recalcule jamais. */
export const REFUS_FACTURATION = ['PEC_NON_CONFIRMEE', 'PEC_VERROUILLEE', 'ACCORD_REQUIS', 'TARIF_PEC_MANQUANT', 'AUCUNE_SEANCE_FACTURABLE'] as const;
export type RefusFacturation = (typeof REFUS_FACTURATION)[number];

/** Signaux calculés à la lecture (jamais stockés). */
export const SIGNAUX_FACTURATION = ['SEANCES_NON_FACTUREES', 'ACCORD_REDUIT_APRES_FACTURE'] as const;
export type SignalFacturation = (typeof SIGNAUX_FACTURATION)[number];

/** Séance facturable : date locale du cabinet (yyyy-MM-dd), montant TTC en millimes. */
export interface LigneFacturePec {
  rendezVousId: string;
  dateSeance: string;
  montantTtcMillimes: number;
}

export interface SeanceNonFacturable {
  rendezVousId: string;
  dateSeance: string;
  raison: RaisonNonFacturable | (string & {});
}

/** Aperçu de facturation d'une PEC : rien n'est écrit, aucun numéro consommé. Totaux au taux COURANT du cabinet (indicatif : le taux est figé à la génération). */
export interface FacturationPec {
  pecId: string;
  patient: PatientNom;
  pecCode: string;
  praticienNom: string;
  base: BaseFacturation | (string & {});
  /** Mode essai (requis, contrat 0.9.0) : vrai tant que le comptable n'a pas confirmé ; la facture générée serait un document d'essai. */
  essai: boolean;
  generable: boolean;
  refus?: RefusFacturation | (string & {}) | null;
  factureActive?: FactureRef | null;
  seancesFacturables: LigneFacturePec[];
  seancesNonFacturables: SeanceNonFacturable[];
  totalTtcMillimes: number;
  totalHtMillimes: number;
  totalTvaMillimes: number;
  tauxTvaBp: number;
  tarifCnamMillimes?: number | null;
  faites: number;
  planifiees: number;
  restantes?: number | null;
  signaux: (SignalFacturation | (string & {}))[];
}
/** Corps de POST /pec/{id}/facture : valeurs LUES DE L'APERÇU (jamais recalculées par le client) ; ignorées si la facture existe déjà. */
export interface GenererFacturePecRequest {
  nbSeances: number;
  totalTtcMillimes: number;
}

/**
 * Facture CNAM ou avoir, INSTANTANÉ figé à l'émission (document légal) : le nom du patient, le praticien et l'émetteur sont ceux copiés à l'émission.
 * `lignes` est vide pour un AVOIR. Montants en millimes entiers, négatifs pour un avoir.
 */
export interface FacturePec {
  id: string;
  type: TypeFacture;
  essai: boolean;
  annee: number;
  numero: number;
  /** Numéro tel que le serveur le formate (0001/2026 ou E-0001/2026) : affiché sans transformation. */
  numeroAffiche: string;
  statut: StatutDocument;
  dateEmission: string;
  pecId: string;
  pecCode: string;
  patientId: string;
  clientNom: string;
  praticienNom: string;
  base: BaseFacturation | (string & {});
  nbSeances: number;
  datePremiereSeance: string;
  dateDerniereSeance: string;
  tauxTvaBp: number;
  totalTtcMillimes: number;
  totalHtMillimes: number;
  totalTvaMillimes: number;
  lignes: LigneFacturePec[];
  emetteurNom: string;
  emetteurIdentifiantFiscal?: string | null;
  emetteurAdresse?: string | null;
  factureOrigineId?: string | null;
  factureOrigineNumeroAffiche?: string | null;
  motifAvoir?: MotifAvoir | (string & {}) | null;
}
