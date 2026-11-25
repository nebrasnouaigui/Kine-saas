/**
 * Catalogue des messages de déblocage « ce qui se passe / comment se débloquer / qui peut le faire » (ADR-030 décision 6).
 *
 * SQUELETTE livré par S-UI-1b : deux entrées de démonstration (une avec issue, une sans issue). La tranche S-UI-3a le remplit avec les 24 codes de
 * `workflows-metier.md` section 3. Les textes sont dans `fr.json` sous `deblocage.<CODE>[.<RAISON>].{quoi,comment,qui}` (le « comment » est écrit à
 * l'infinitif : « Annuler la facture par un avoir... », repris par « Demandez au kiné : annuler la facture... » pour l'autre rôle).
 */
export type RoleQuiPeutDeblocage = 'KINE' | 'SECRETAIRE' | 'TOUS' | 'PERSONNE';

/** Contexte fourni par l'écran (identifiants de l'objet concerné, par exemple pour bâtir le lien). */
export type ContexteDeblocage = Readonly<Record<string, unknown>>;

/** Le moyen de se débloquer : un lien (route) ou une action, jamais les deux. */
export interface LienDeblocage {
  libelleCle: string;
  testid: string;
  chemin?: string;
  declencher?: () => void;
}

export interface EntreeDeblocage {
  roleQuiPeut: RoleQuiPeutDeblocage;
  /** Construit le moyen de se débloquer pour le rôle qui peut. Absent = texte seul. */
  lien?: (contexte: ContexteDeblocage) => LienDeblocage | null;
}

export const CATALOGUE_DEBLOCAGE: Record<string, EntreeDeblocage> = {
  SEANCE_FACTUREE: {
    roleQuiPeut: 'KINE',
    lien: (ctx) => ({ libelleCle: 'deblocage.SEANCE_FACTUREE.lien', testid: 'deblocage-lien-facture', chemin: typeof ctx['cheminLien'] === 'string' ? ctx['cheminLien'] : undefined }),
  },
  // Trou 7 : aucune correction possible pour l'instant. Variante « sans issue » : aucun chemin inventé.
  PEC_VERROUILLEE: { roleQuiPeut: 'PERSONNE' },
};

/** Entrée du catalogue pour `code` et `raison` : `CODE.RAISON` si elle existe, sinon `CODE`. `null` si le code est inconnu. */
export function resoudreEntree(
  code: string,
  raison: string | undefined,
  catalogue: Readonly<Record<string, EntreeDeblocage>> = CATALOGUE_DEBLOCAGE,
): { cle: string; entree: EntreeDeblocage } | null {
  const avecRaison = raison ? `${code}.${raison}` : null;
  if (avecRaison && catalogue[avecRaison]) return { cle: avecRaison, entree: catalogue[avecRaison] };
  return catalogue[code] ? { cle: code, entree: catalogue[code] } : null;
}

/** Clé i18n d'une des trois parties d'un message. */
export const cleDeblocage = (cle: string, partie: 'quoi' | 'comment' | 'qui'): string => `deblocage.${cle}.${partie}`;
