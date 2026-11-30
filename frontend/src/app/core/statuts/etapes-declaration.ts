import { EtapeUi } from '../../shared/ui/etapes.component';
import { ActionDeclaration, actionDeclaration } from './statut-declaration';

/**
 * Stepper de la déclaration (S7a lot 2) : « Brouillon », « Confirmée », « Déposée », « Terminée ». UNE table de décision (statut, nombre de factures), aucune règle métier :
 * le front nomme l'état que le serveur a décidé et l'action recommandée vient de `statut-declaration` (source unique, D-23). UN seul bouton principal.
 * Libellés honnêtes : « Déposée le jj/mm/aaaa » (jamais « acceptée »), « Terminée (clôturée par vous) » (jamais « remboursée », ADR-032).
 */
export interface EntreeEtapesDeclaration {
  statut: string;
  nbFactures: number;
  /** Jour du dépôt, `yyyy-MM-dd` (jour du cabinet, saisi par le kiné). */
  dateDepot?: string | null;
}

export interface VueEtapesDeclaration {
  etapes: EtapeUi[];
  action: ActionDeclaration;
}

const CODES = ['BROUILLON', 'CONFIRMEE', 'DEPOSEE', 'TERMINEE'] as const;
type Etat = EtapeUi['etat'];

/** États des quatre étapes par statut. Déposée = « Terminée » à faire (clôture manuelle) ; un statut inconnu ne dit rien (tout « à venir »). */
const ETATS: Record<string, readonly Etat[]> = {
  BROUILLON: ['en_cours', 'a_venir', 'a_venir', 'a_venir'],
  CONFIRMEE: ['fait', 'en_cours', 'a_venir', 'a_venir'],
  DEPOSEE: ['fait', 'fait', 'fait', 'en_cours'],
  TERMINEE: ['fait', 'fait', 'fait', 'fait'],
};
const INCONNUS: readonly Etat[] = ['a_venir', 'a_venir', 'a_venir', 'a_venir'];

/** `yyyy-MM-dd` vers `jj/mm/aaaa`, sans fuseau (c'est déjà un jour du cabinet). Une valeur mal formée est rendue telle quelle. */
export const jourFr = (iso: string): string => {
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(iso);
  return m ? `${m[3]}/${m[2]}/${m[1]}` : iso;
};

export function etapesDeclaration(e: EntreeEtapesDeclaration): VueEtapesDeclaration {
  const etats = Object.prototype.hasOwnProperty.call(ETATS, e.statut) ? ETATS[e.statut] : INCONNUS;
  const etapes = CODES.map((code, i): EtapeUi => ({ code, libelleCle: `declaration.etapes.${code}`, etat: etats[i], ...detail(code, e) }));
  return { etapes, action: actionDeclaration(e.statut, e.nbFactures) };
}

function detail(code: (typeof CODES)[number], e: EntreeEtapesDeclaration): Pick<EtapeUi, 'detailCle' | 'parametres'> {
  if (code === 'BROUILLON' && e.statut === 'BROUILLON') return { detailCle: e.nbFactures > 0 ? 'declaration.etapes.brouillonPret' : 'declaration.etapes.brouillonVide' };
  if (code === 'CONFIRMEE' && e.statut === 'CONFIRMEE') return { detailCle: 'declaration.etapes.confirmeePrete' };
  if (code === 'DEPOSEE' && (e.statut === 'DEPOSEE' || e.statut === 'TERMINEE')) {
    return e.dateDepot ? { detailCle: 'declaration.etapes.deposeeLe', parametres: { date: jourFr(e.dateDepot) } } : { detailCle: 'declaration.etapes.deposeeSansDate' };
  }
  if (code === 'TERMINEE' && e.statut === 'TERMINEE') return { detailCle: 'declaration.etapes.terminee' };
  return {};
}
