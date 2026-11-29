// Types alignés à la main sur docs/architecture/openapi.yaml (tag encaissement, contrat S6a), ADR-011.
// Montants : entiers de millimes (int64). Taux : points de base. Aucune décimale côté API.

import type { RefDeclaration } from './declaration.models';
import type { Facture } from './facture.models';

export const MODES_PAIEMENT = ['ESPECES', 'CHEQUE', 'VIREMENT'] as const;
export type ModePaiement = (typeof MODES_PAIEMENT)[number];

/** Statut de la créance ; le solde dit si elle est payée. */
export type StatutEncaissement = 'OUVERTE' | 'ABANDONNEE';

/** FACTURE : une facture numérotée (patient hors CNAM ou séance hors accord). RECU : un reçu par paiement (part du patient avec PEC). */
export type TypeDocument = 'FACTURE' | 'RECU';

/** Minimisation (D-26) : ni téléphone, ni date de naissance, ni adresse. */
export interface PatientNom {
  id: string;
  nom: string;
  prenom: string;
}

export interface Paiement {
  id: string;
  type: 'PAIEMENT' | 'ANNULATION';
  montantMillimes: number;
  mode: ModePaiement;
  /** Jour de saisie, fuseau du cabinet. */
  datePaiement: string;
  annulePaiementId?: string | null;
  recuId?: string | null;
  createdAt: string;
}

/** Facture associée à l'encaissement (référence légère ; le détail est GET /factures/{id}). */
export interface FactureRef {
  id: string;
  numeroAffiche: string;
  statut: StatutDocument;
  type: TypeFacture;
  /** Vrai tant que le cabinet est en mode essai : document sans valeur fiscale. */
  essai: boolean;
  /** S7a (contrat 0.12.0, additif) : déclaration ACTIVE qui contient la facture ; nulle sinon (y compris après un retrait). */
  declaration?: RefDeclaration | null;
}

export type StatutDocument = 'EMISE' | 'ANNULEE';
export type TypeFacture = 'FACTURE' | 'AVOIR';

/** `requise` : la séance a changé de PEC ou de hors accord depuis l'ouverture ; rien n'est modifié automatiquement. */
export type MotifRegularisation = 'PEC_AJOUTEE' | 'PEC_RETIREE' | 'PEC_CHANGEE' | 'HORS_ACCORD_MODIFIE';
export interface Regularisation {
  requise: boolean;
  /** Nul si `requise` est faux. */
  motif: MotifRegularisation | (string & {}) | null;
}

/** Avertissement non bloquant ; un client tolère une valeur inconnue. */
export type AvertissementEncaissement = 'TARIF_PEC_MANQUANT' | 'PART_CNAM_A_REGULARISER' | (string & {});

export interface Encaissement {
  id: string;
  version: number;
  rendezVousId: string;
  patient: PatientNom;
  pecId?: string | null;
  horsAccord: boolean;
  debutSeance: string;
  tarifTotalMillimes: number;
  partCnamMillimes: number;
  resteAChargeMillimes: number;
  totalPayeMillimes: number;
  soldeMillimes: number;
  statut: StatutEncaissement;
  typeDocument: TypeDocument;
  facture?: FactureRef | null;
  /** D-69 (contrat 0.9.0) : facture CNAM ACTIVE qui porte la séance ; nul si elle n'est pas facturée à la CNAM, y compris après l'avoir. */
  factureCnam?: FactureRef | null;
  regularisation: Regularisation;
  paiements: Paiement[];
  avertissements: AvertissementEncaissement[];
}

export interface OuvrirEncaissement {
  rendezVousId: string;
  /** Absent : tarif par défaut du cabinet ; sans défaut : 400 REQUIRED. */
  tarifTotalMillimes?: number;
}

// ---- T4 à T8 : paiements, reçu, caisse, impayés, solde, correction (contrat 0.8.0) ----

export interface PaiementRequest {
  /** Millimes entiers, de 1 au solde (sinon 400 OUT_OF_RANGE). */
  montantMillimes: number;
  mode: ModePaiement;
  /** Version de l'encaissement lue à l'écran (une double soumission donne 409 VERSION_CONFLICT). */
  version: number;
}

/** Reçu d'un paiement d'un patient AVEC PEC (document non fiscal, PROVISOIRE QO-49). */
export interface Recu {
  id: string;
  /** Créance du paiement (contrat 0.8.0, additif) : permet de retrouver la PEC de la séance pour le document (D-C9). Absent d'un serveur plus ancien. */
  encaissementId?: string;
  annee: number;
  numero: number;
  /** R-0001/2026 : affiché tel quel. */
  numeroAffiche: string;
  statut: 'EMIS' | 'ANNULE';
  patient: PatientNom;
  debutSeance: string;
  montantMillimes: number;
  mode: ModePaiement;
  datePaiement: string;
  /** Clé i18n de la mention « ne tient pas lieu de facture ». */
  mentionCle: string;
}

/** Réponse d'un paiement ou d'une annulation : l'écriture, le reçu OU la facture émise (le cas échéant) et l'encaissement à jour. */
export interface PaiementEmis {
  paiement: Paiement;
  recu?: Recu | null;
  facture?: Facture | null;
  encaissement: Encaissement;
}

export interface LigneCaisse {
  paiement: Paiement;
  patient: PatientNom;
}

export type TotauxParMode = Record<ModePaiement, number>;

export interface Caisse {
  date: string;
  totauxParMode: TotauxParMode;
  totalGeneralMillimes: number;
  lignes: LigneCaisse[];
}

export interface PageEncaissement {
  content: Encaissement[];
  page: number;
  size: number;
  totalElements: number;
}

export interface SoldePatient {
  totalNonPayeMillimes: number;
  encaissementsImpayes: number;
  seancesAEncaisser: number;
  encaissementsARegulariser: number;
}

export interface CorrigerRequest {
  /** Nul ou absent : tarif inchangé. */
  tarifTotalMillimes?: number | null;
  version: number;
}
