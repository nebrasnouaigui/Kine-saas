import { Nuance } from './nuances';

/**
 * Statuts affichés d'une déclaration CNAM (S7a, D-23 : source unique, aucun écran ne les nomme ailleurs). Libellés honnêtes : « Déposée » veut dire que le kiné
 * atteste avoir remis le dossier, jamais « acceptée » ; « Terminée » est une clôture manuelle, jamais « remboursée » (ADR-032).
 * Le code est stable (`data-code` lu par les e2e) ; le libellé vient de `fr.json` (`statut.declaration.<code>`).
 */
export const CODES_STATUT_DECLARATION = ['BROUILLON', 'CONFIRMEE', 'DEPOSEE', 'TERMINEE', 'INCONNU'] as const;
export type CodeStatutDeclaration = (typeof CODES_STATUT_DECLARATION)[number];

export interface LigneStatutDeclaration {
  code: CodeStatutDeclaration;
  libelleCle: string;
  nuance: Nuance;
}

/**
 * Action recommandée (le SEUL bouton principal du détail). Confirmer, Déposer et Terminer sont IRRÉVERSIBLES : chacun passe par un dialogue aux libellés d'action.
 * Un brouillon vide propose d'ajouter des factures ; dès qu'il en contient, « Confirmer » devient l'action principale et « Ajouter » passe en secondaire.
 */
export type ActionDeclaration = 'AJOUTER_FACTURES' | 'CONFIRMER' | 'DEPOSER' | 'TERMINER' | 'AUCUNE';

const TABLE: Record<Exclude<CodeStatutDeclaration, 'INCONNU'>, { nuance: Nuance; modifiable: boolean; action: (nbFactures: number) => ActionDeclaration }> = {
  BROUILLON: { nuance: 'neutre', modifiable: true, action: (n) => (n > 0 ? 'CONFIRMER' : 'AJOUTER_FACTURES') },
  CONFIRMEE: { nuance: 'cours', modifiable: false, action: () => 'DEPOSER' },
  DEPOSEE: { nuance: 'cours', modifiable: false, action: () => 'TERMINER' },
  TERMINEE: { nuance: 'succes', modifiable: false, action: () => 'AUCUNE' },
};

const connu = (statut: string): statut is Exclude<CodeStatutDeclaration, 'INCONNU'> => Object.prototype.hasOwnProperty.call(TABLE, statut);

/** Un statut futur ou absent devient « inconnu » (jamais une pastille vide, jamais modifiable). */
export function statutDeclaration(statut: string): LigneStatutDeclaration {
  const code: CodeStatutDeclaration = connu(statut) ? statut : 'INCONNU';
  return { code, libelleCle: `statut.declaration.${code}`, nuance: connu(statut) ? TABLE[statut].nuance : 'neutre' };
}

/** Seul le brouillon ajoute et retire des factures (le serveur refuse le reste : 409 DECLARATION_FIGEE). */
export function declarationModifiable(statut: string): boolean {
  return connu(statut) && TABLE[statut].modifiable;
}

/** Le bureau ne change que pour un brouillon VIDE (L1.4 ; le serveur refuse sinon : DECLARATION_NON_VIDE). */
export function bureauModifiable(statut: string, nbFactures: number): boolean {
  return declarationModifiable(statut) && nbFactures === 0;
}

export function actionDeclaration(statut: string, nbFactures = 0): ActionDeclaration {
  return connu(statut) ? TABLE[statut].action(nbFactures) : 'AUCUNE';
}
