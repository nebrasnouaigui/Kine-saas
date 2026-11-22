// Types alignés à la main sur docs/architecture/openapi.yaml (tag encaissement, contrat S6a), ADR-011.
// Montants : entiers de millimes (int64). Taux : points de base. Aucune décimale côté API.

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
  regularisation: Regularisation;
  paiements: Paiement[];
  avertissements: AvertissementEncaissement[];
}

export interface OuvrirEncaissement {
  rendezVousId: string;
  /** Absent : tarif par défaut du cabinet ; sans défaut : 400 REQUIRED. */
  tarifTotalMillimes?: number;
}
