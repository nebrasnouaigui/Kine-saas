// Types alignés à la main sur docs/architecture/openapi.yaml v0.12.0 (tag declaration, lot 1), ADR-011, ADR-031. LE contrat est isolé ICI et dans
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

/** Une ligne de « À déclarer » : une LigneDeclaration plus l'ancienneté. `autreBureau` est toujours faux côté serveur (D-161). */
export interface ADeclarerItem extends LigneDeclaration {
  ancienneteJours: number;
  /** Vrai si l'ancienneté est STRICTEMENT supérieure au seuil du cabinet. */
  enAlerte: boolean;
  autreBureau: boolean;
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

/** Déclaration ACTIVE qui contient une facture (`FactureRef.declaration`) ; nulle après un retrait. Pas de date de dépôt : voir la recette (point à réconcilier). */
export interface RefDeclaration {
  id: string;
  codeAffiche?: string | null;
  statut: StatutDeclaration | (string & {});
}

export interface BureauDeclarationRequest {
  bureauCnam: string;
}

export interface AjouterFacturesDeclaration {
  factureIds: string[];
}
