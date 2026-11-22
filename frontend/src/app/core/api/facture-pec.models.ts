// Types alignés à la main sur docs/architecture/openapi.yaml v0.9.0 (tag facturation-pec, schéma FacturationPec ; extrait normatif du plan S6b, section 5), ADR-011.
import type { FactureRef, PatientNom } from './encaissement.models';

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
