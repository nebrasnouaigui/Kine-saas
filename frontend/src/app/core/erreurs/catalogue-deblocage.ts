/**
 * Catalogue des messages de déblocage « ce qui se passe / comment se débloquer / qui peut le faire » (ADR-030 décision 6).
 *
 * Rempli par S-UI-3a avec les 24 codes de `workflows-metier.md` section 3 (squelette de 1b : deux entrées). Les textes sont dans `fr.json` sous `deblocage.<CODE>[.<RAISON>].{quoi,comment,qui}` (le « comment » est écrit à
 * l'infinitif : « Annuler la facture par un avoir... », repris par « Demandez au kiné : annuler la facture... » pour l'autre rôle).
 */
export type RoleQuiPeutDeblocage = 'KINE' | 'SECRETAIRE' | 'TOUS' | 'PERSONNE';

/** Contexte fourni par l'écran (identifiants de l'objet concerné, par exemple pour bâtir le lien). */
export type ContexteDeblocage = Readonly<Record<string, unknown>>;

/** Le moyen de se débloquer : un lien (route) ou une action, jamais les deux. */
export interface LienDeblocage {
  libelleCle: string;
  testid: string;
  /** `data-testid` du bouton lui-même quand l'écran en conserve un ancien ; par défaut `deblocage-action`. */
  testidBouton?: string;
  chemin?: string;
  declencher?: () => void;
}

export interface EntreeDeblocage {
  roleQuiPeut: RoleQuiPeutDeblocage;
  /** Construit le moyen de se débloquer pour le rôle qui peut. Absent = texte seul. */
  lien?: (contexte: ContexteDeblocage) => LienDeblocage | null;
}

const texte = (v: unknown): string | undefined => (typeof v === 'string' && v ? v : undefined);

/** Lien vers un écran : `contexte.cheminLien` (route) ou `contexte.actionLien` (fonction), selon ce que l'écran sait. Rien de connu = pas de moyen affiché. */
const lienVers =
  ({ libelleCle, testid }: { libelleCle: string; testid: string }) =>
  (ctx: ContexteDeblocage): LienDeblocage | null => {
    const chemin = texte(ctx['cheminLien']);
    const declencher = typeof ctx['actionLien'] === 'function' ? (ctx['actionLien'] as () => void) : undefined;
    return chemin || declencher ? { libelleCle, testid, chemin, declencher: chemin ? undefined : declencher } : null;
  };

/** « Recharger » : recharge CET objet (l'écran fournit `contexte.recharger`), sans quitter la page (U3a.9). */
const lienRecharger = (ctx: ContexteDeblocage): LienDeblocage | null => {
  if (typeof ctx['recharger'] !== 'function') return null;
  // L'écran peut conserver son ancien data-testid de bouton (`lienRecharger: { testid: 'pec-recharger' }`) : aucun identifiant e2e ne disparaît.
  const perso = (ctx['lienRecharger'] as { testid?: string } | undefined)?.testid;
  return { libelleCle: 'deblocage.recharger', testid: 'deblocage-recharger', testidBouton: perso, declencher: ctx['recharger'] as () => void };
};

const KINE: EntreeDeblocage = { roleQuiPeut: 'KINE' };
const LIEN_ACCORD: EntreeDeblocage = { roleQuiPeut: 'KINE', lien: lienVers({ libelleCle: 'deblocage.ACCORD_REQUIS.lien', testid: 'deblocage-lien-accord' }) };
/** Variante « sans issue » : aucun chemin inventé (une constante partagée : le catalogue est dans le bundle initial, marge nulle, D-153). */
const PERSONNE: EntreeDeblocage = { roleQuiPeut: 'PERSONNE' };
const TOUS: EntreeDeblocage = { roleQuiPeut: 'TOUS' };
const RECHARGER: EntreeDeblocage = { roleQuiPeut: 'TOUS', lien: lienRecharger };

/**
 * Les 24 codes de l'index de `workflows-metier.md` section 3 (colonne « Qui peut débloquer »), plus les codes d'accès et le message générique (D-116).
 * Une clé `CODE.RAISON` choisit un autre message selon la `raison` du serveur (ou une raison déduite par l'écran, U3a.4 / U3a.5).
 */
export const CATALOGUE_DEBLOCAGE: Record<string, EntreeDeblocage> = {
  // Séance (2.3)
  SEANCE_FACTUREE: { roleQuiPeut: 'KINE', lien: lienVers({ libelleCle: 'deblocage.SEANCE_FACTUREE.lien', testid: 'deblocage-lien-facture' }) },
  SEANCE_ENCAISSEE: { roleQuiPeut: 'KINE', lien: lienVers({ libelleCle: 'deblocage.SEANCE_ENCAISSEE.lien', testid: 'deblocage-lien-encaissement' }) },
  HORS_ACCORD_CONFIRMATION_REQUISE: KINE,
  // Trou 7 : aucune correction possible pour l'instant. Variante « sans issue » : aucun chemin inventé (U3a.6).
  PEC_VERROUILLEE: PERSONNE,
  RDV_DEJA_RATTACHE: TOUS,
  CRENEAU_OCCUPE: TOUS,
  VERSION_CONFLICT: RECHARGER,
  'VERSION_CONFLICT.PEC': RECHARGER,
  'VERSION_CONFLICT.RENDEZ_VOUS': RECHARGER,
  'VERSION_CONFLICT.ENCAISSEMENT': RECHARGER,
  TRANSITION_INTERDITE: RECHARGER,
  // S7a lot 2 : le même 409 pour une DÉCLARATION (raison déduite par l'écran) parle de la déclaration, pas de la PEC.
  'TRANSITION_INTERDITE.DECLARATION': RECHARGER,
  // Encaissement (2.4)
  SEANCE_NON_EFFECTUEE: TOUS,
  ENCAISSEMENT_ABANDONNE: TOUS,
  PAIEMENT_DEJA_ANNULE: TOUS,
  'PAIEMENT_DEJA_ANNULE.LIGNE_ANNULATION': TOUS,
  DOCUMENT_NON_FACTURABLE: TOUS,
  'DOCUMENT_NON_FACTURABLE.RECU': TOUS,
  'DOCUMENT_NON_FACTURABLE.RESTE_A_CHARGE_NUL': TOUS,
  ENCAISSEMENT_NON_CORRIGEABLE: KINE,
  'ENCAISSEMENT_NON_CORRIGEABLE.PAIEMENT_ACTIF': KINE,
  'ENCAISSEMENT_NON_CORRIGEABLE.FACTURE_ACTIVE': KINE,
  'ENCAISSEMENT_NON_CORRIGEABLE.ENCAISSEMENT_ABANDONNE': TOUS,
  FACTURE_DEJA_ANNULEE: TOUS,
  // PEC (2.1, 2.2)
  PEC_INCOMPLETE: KINE,
  PEC_REFUSEE: KINE,
  PEC_FIGEE: KINE,
  CODE_PEC_DEJA_UTILISE: KINE,
  PEC_FACTUREE: { roleQuiPeut: 'KINE', lien: lienVers({ libelleCle: 'deblocage.PEC_FACTUREE.lien', testid: 'deblocage-lien-facture-pec' }) },
  // Facture CNAM (2.7)
  // U3b.4 : « première action de déblocage » : le lien n'apparaît que si l'écran fournit l'action (`contexte.actionLien`), jamais ailleurs.
  PEC_NON_CONFIRMEE: { roleQuiPeut: 'KINE', lien: lienVers({ libelleCle: 'deblocage.PEC_NON_CONFIRMEE.lien', testid: 'deblocage-lien-confirmer' }) },
  ACCORD_REQUIS: LIEN_ACCORD,
  'ACCORD_REQUIS.EN_ATTENTE': LIEN_ACCORD,
  'ACCORD_REQUIS.REFUSEE': { roleQuiPeut: 'KINE', lien: lienVers({ libelleCle: 'deblocage.ACCORD_REQUIS.REFUSEE.lien', testid: 'deblocage-lien-accord' }) },
  TARIF_PEC_MANQUANT: KINE,
  AUCUNE_SEANCE_FACTURABLE: TOUS,
  LISTE_SEANCES_CHANGEE: { roleQuiPeut: 'KINE', lien: (ctx) => (lienRecharger(ctx) ? { ...lienRecharger(ctx)!, libelleCle: 'deblocage.LISTE_SEANCES_CHANGEE.lien' } : null) },
  // Déclaration CNAM (S7a, plan 7.1). Les variantes `.BROUILLON` (le kiné peut retirer la facture) et `.FIGEE` (sans issue, comme PEC_VERROUILLEE) sont choisies par la `raison` du serveur ;
  // sans raison (serveur ancien) on se replie sur la variante SANS ISSUE : jamais un chemin inventé. Le lien vers la déclaration vient de `declarationId` (erreur-metier.ts).
  BUREAU_DIFFERENT: { roleQuiPeut: 'KINE', lien: lienVers({ libelleCle: 'deblocage.BUREAU_DIFFERENT.lien', testid: 'deblocage-lien-declaration-nouvelle' }) },
  FACTURE_DEJA_DECLAREE: PERSONNE,
  'FACTURE_DEJA_DECLAREE.BROUILLON': { roleQuiPeut: 'KINE', lien: lienVers({ libelleCle: 'deblocage.FACTURE_DEJA_DECLAREE.BROUILLON.lien', testid: 'deblocage-lien-declaration' }) },
  'FACTURE_DEJA_DECLAREE.FIGEE': PERSONNE,
  FACTURE_NON_DECLARABLE: KINE,
  FACTURE_ESSAI_NON_DECLARABLE: PERSONNE,
  FACTURE_HORS_CNAM: PERSONNE,
  FACTURE_DECLAREE: PERSONNE,
  'FACTURE_DECLAREE.BROUILLON': { roleQuiPeut: 'KINE', lien: lienVers({ libelleCle: 'deblocage.FACTURE_DECLAREE.BROUILLON.lien', testid: 'deblocage-lien-declaration' }) },
  'FACTURE_DECLAREE.FIGEE': PERSONNE,
  DECLARATION_FIGEE: PERSONNE,
  DECLARATION_VIDE: { roleQuiPeut: 'KINE', lien: lienVers({ libelleCle: 'deblocage.DECLARATION_VIDE.lien', testid: 'deblocage-lien-ajouter-factures' }) },
  DECLARATION_NON_VIDE: KINE,
  DECLARATION_INCOMPLETE: KINE,
  // Au DÉPÔT (raison déduite par l'écran) : la déclaration est déjà confirmée, on ne peut plus retirer de facture (D-179) : variante SANS ISSUE, aucun chemin inventé.
  'DECLARATION_INCOMPLETE.DEPOT': PERSONNE,
  DECLARATION_PLEINE: KINE,
  // Accès, réseau, inconnu (U3a.7, trou 24, D-116)
  ACCES_REFUSE: KINE,
  RESSOURCE_INTROUVABLE: TOUS,
  NETWORK: TOUS,
  ERREUR_GENERIQUE: TOUS,
};

/** Codes de base (sans raison) connus du catalogue : sert à décider si une erreur d'API a un message de déblocage ou tombe sur le message générique. */
export const CODES_CATALOGUE: readonly string[] = Object.keys(CATALOGUE_DEBLOCAGE).filter((c) => !c.includes('.'));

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

/**
 * Comme `resoudreEntree`, mais ne renvoie jamais « rien » hors développement (D-116) : un code inconnu (futur serveur) se résout sur le message générique
 * au lieu de clés de traduction absentes. En développement (`strict`), il lève une erreur pour que le catalogue soit complété.
 */
export function resoudreAvecRepli(code: string, raison: string | undefined, strict: boolean): { cle: string; entree: EntreeDeblocage } {
  const trouve = resoudreEntree(code, raison);
  if (trouve) return trouve;
  if (strict) throw new Error(`MessageDeblocage : code « ${code} » absent du catalogue (core/erreurs/catalogue-deblocage.ts).`);
  return { cle: 'ERREUR_GENERIQUE', entree: CATALOGUE_DEBLOCAGE['ERREUR_GENERIQUE'] };
}
