// Types alignés à la main sur docs/architecture/openapi.yaml (tag facture, contrat S6a/S6b-palier 1), ADR-011.
import type { StatutDocument, TypeFacture } from './encaissement.models';

/** Motifs d'avoir proposés en liste (clés i18n avoir.motif.*). */
export const MOTIFS_AVOIR = ['ERREUR_MONTANT', 'ERREUR_PATIENT', 'SEANCE_NON_REALISEE', 'REGULARISATION_CNAM', 'AUTRE'] as const;
export type MotifAvoir = (typeof MOTIFS_AVOIR)[number];

export interface AvoirRequest {
  motif: MotifAvoir;
}

/** Facture ou avoir à imprimer. Document légal : le nom du patient et l'émetteur sont ceux copiés à l'émission (instantané). */
export interface Facture {
  id: string;
  type: TypeFacture;
  statut: StatutDocument;
  encaissementId: string;
  patientId: string;
  /** Mode essai : numéro E-0001/2026, filigrane, aucune valeur fiscale. */
  essai: boolean;
  annee: number;
  numero: number;
  /** Numéro tel que le serveur le formate (0001/2026 ou E-0001/2026) : affiché sans transformation. */
  numeroAffiche: string;
  dateEmission: string;
  datePrestation: string;
  clientNom: string;
  emetteurNom: string;
  emetteurAdresse?: string | null;
  emetteurIdentifiantFiscal?: string | null;
  /** Montants en millimes ; négatifs pour un avoir. */
  totalHtMillimes: number;
  totalTvaMillimes: number;
  totalTtcMillimes: number;
  /** Taux mémorisé à l'émission (points de base) : un changement ultérieur du taux du cabinet ne modifie pas le document. */
  tauxTvaBp: number;
  motifAvoir?: MotifAvoir | (string & {}) | null;
  factureOrigineId?: string | null;
}
