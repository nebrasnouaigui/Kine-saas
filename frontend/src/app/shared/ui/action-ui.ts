/** Rôle qui peut faire une action (S-UI) : sert au texte « À faire par le kiné : ... » et « Demandez au kiné : ... ». */
export type RoleQuiPeut = 'KINE' | 'SECRETAIRE';

/**
 * Une action proposée à l'utilisateur (ADR-030 décision 4). Les `data-testid` existants des écrans passent tels quels par `testid`.
 * Sans le droit `permission`, `ProchaineAction` n'affiche JAMAIS un bouton grisé muet : il affiche « À faire par le kiné : <action> ».
 */
export interface ActionUi {
  id: string;
  /** Clé i18n du libellé du bouton. */
  libelleCle: string;
  ariaLabelCle?: string;
  /** Paramètres d'interpolation de `ariaLabelCle` (par exemple le patient et l'heure d'une séance : le bouton se lit en contexte). */
  ariaLabelParametres?: Record<string, unknown>;
  testid: string;
  /** Droit requis (`auth.a(permission)`) ; absent = toujours permis. Le serveur reste l'autorité (un 403 doit rester géré). */
  permission?: string;
  /** Rôle à qui revient l'action quand le droit manque ; par défaut le kiné. */
  roleQuiPeut?: RoleQuiPeut;
  /** Clé i18n de l'action à la forme de phrase (« valider la séance au-delà de l'accord ») pour « À faire par le kiné : ... ». Sinon le libellé du bouton, première lettre en minuscule. */
  roleLibelleCle?: string;
  /**
   * Action PRINCIPALE sans le droit : faux = rien n'est rendu (ni bouton ni « À faire par ») ; défaut vrai = « À faire par le kiné : ... » (D-128).
   * Une action SECONDAIRE sans droit est toujours omise.
   */
  texteSansDroit?: boolean;
  /** Marque l'action comme principale ; deux principales dans un même bloc = erreur de développement. */
  principale?: boolean;
  declencher: () => void;
  /** Désactivée : exige `raisonCle`, affichée à côté (D-C2), jamais de bouton grisé muet. */
  desactivee?: boolean;
  raisonCle?: string;
}
