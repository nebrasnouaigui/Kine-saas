import type { FacturePec } from './facture-pec.models';
import type { MemoireSeances } from './memoire.models';

// Types alignés à la main sur docs/architecture/openapi.yaml v0.13.0 (tag declaration, lots 1 et 2), ADR-011, ADR-031. LE contrat est isolé ICI et dans
// `features/declaration/declaration.service.ts` : si le serveur réel dévie, seuls ces deux fichiers et le mock changent. Montants en millimes entiers.

export const STATUTS_DECLARATION = ['BROUILLON', 'CONFIRMEE', 'DEPOSEE', 'TERMINEE'] as const;
export type StatutDeclaration = (typeof STATUTS_DECLARATION)[number];

/** Avertissement non bloquant ; le catalogue est extensible (le client tolère une valeur inconnue). */
export type AvertissementDeclaration = 'BUREAU_CNAM_INCONNU' | (string & {});

/** Bornes du contrat : 50 factures par appel d'ajout, 200 par déclaration (plan S7a, D11). */
export const MAX_FACTURES_PAR_AJOUT = 50;
export const MAX_FACTURES_PAR_DECLARATION = 200;

/** `DEC/MM/AAAA/NNN` décomposé ; nul tant que la déclaration est un brouillon (le code est attribué à la confirmation, lot 2). */
export interface CodeDeclaration {
  annee: number;
  mois: number;
  numero: number;
}

export interface ResumeDeclaration {
  nbFactures: number;
  totalTtcMillimes: number;
  totalHtMillimes: number;
  totalTvaMillimes: number;
}

/** Une facture de la déclaration : `clientNom` est le nom copié sur la facture, aucune autre donnée du patient. */
export interface LigneDeclaration {
  factureId: string;
  numeroAffiche: string;
  dateEmission: string;
  clientNom: string;
  pecId: string;
  pecCode: string;
  bureauCnam: string;
  nbSeances: number;
  datePremiereSeance: string;
  dateDerniereSeance: string;
  /** Fréquence PRESCRITE de la PEC (valeur courante) ; nulle si non renseignée. */
  frequenceParSemaine?: number | null;
  totalTtcMillimes: number;
}

export interface Declaration {
  id: string;
  code?: CodeDeclaration | null;
  /** `DEC/MM/AAAA/NNN` ; nul pour un brouillon. */
  codeAffiche?: string | null;
  statut: StatutDeclaration | (string & {});
  bureauCnam: string;
  avertissements: AvertissementDeclaration[];
  creeeLe: string;
  creeParNom?: string | null;
  confirmeeLe?: string | null;
  dateDepot?: string | null;
  termineeLe?: string | null;
  resume: ResumeDeclaration;
  lignes: LigneDeclaration[];
}

export interface DeclarationResume {
  id: string;
  code?: CodeDeclaration | null;
  codeAffiche?: string | null;
  statut: StatutDeclaration | (string & {});
  bureauCnam: string;
  creeeLe: string;
  nbFactures: number;
  totalTtcMillimes: number;
}

export interface PageDeclarations {
  content: DeclarationResume[];
  page: number;
  size: number;
  totalElements: number;
}

/** Une ligne de « À déclarer » : une LigneDeclaration plus l'ancienneté (`autreBureau` est SUPPRIMÉ du contrat 0.13.0, D-161, D-186). */
export interface ADeclarerItem extends LigneDeclaration {
  ancienneteJours: number;
  /** Vrai si l'ancienneté est STRICTEMENT supérieure au seuil du cabinet. */
  enAlerte: boolean;
}

export interface ADeclarer {
  seuilJours: number;
  /** Vrai si le cabinet n'a pas de confirmation écrite du comptable : aucune facture n'est alors déclarable. */
  modeEssai: boolean;
  /** Factures d'essai non proposées. */
  nbEssaiIgnorees: number;
  /** Vrai si la liste est limitée à 500 éléments. */
  tronque: boolean;
  /** Présent seulement pour les propositions d'un brouillon : factures d'un AUTRE bureau (non listées). */
  nbAutreBureau?: number | null;
  items: ADeclarerItem[];
}

export interface ADeclarerResume {
  seuilJours: number;
  nbADeclarer: number;
  nbEnAlerte: number;
  modeEssai: boolean;
}

/** Déclaration ACTIVE qui contient une facture (`FactureRef.declaration`) ; nulle après un retrait. `dateDepot` (yyyy-MM-dd) : nul tant qu'elle n'est ni DEPOSEE ni TERMINEE (D-168). */
export interface RefDeclaration {
  id: string;
  codeAffiche?: string | null;
  statut: StatutDeclaration | (string & {});
  dateDepot?: string | null;
}

export interface BureauDeclarationRequest {
  bureauCnam: string;
}

export interface AjouterFacturesDeclaration {
  factureIds: string[];
}

/** Corps facultatif de POST …/depot : jour du dépôt (yyyy-MM-dd) ; absent = le jour du cabinet. 400 `dateDepot` OUT_OF_RANGE (params min et max) s'il est futur ou avant la confirmation. */
export interface DepotDeclarationRequest {
  dateDepot?: string | null;
}

/** Raisons d'une facture ou d'une PEC qui empêche la confirmation ou le dépôt (extension `factures` du 409 DECLARATION_INCOMPLETE, ProblemeDeclarationIncomplete). */
export const RAISONS_DECLARATION_INCOMPLETE = ['HORS_CNAM', 'AVOIR', 'ANNULEE', 'ESSAI', 'BUREAU_DIFFERENT', 'PEC_NON_DEPOSABLE'] as const;
export interface FactureIncomplete {
  factureId: string;
  raison: (typeof RAISONS_DECLARATION_INCOMPLETE)[number] | (string & {});
}

/** GET …/factures-imprimables : la déclaration (mêmes totaux que l'écran) et ses factures, dans l'ordre des numéros. */
export interface FacturesImprimablesDeclaration {
  declaration: Declaration;
  factures: FacturePec[];
}

/** GET …/memoires-seances : la déclaration et un mémoire de séances par PEC (recalculé à chaque lecture). */
export interface MemoiresImprimablesDeclaration {
  declaration: Declaration;
  memoires: MemoireSeances[];
}
