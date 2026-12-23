import { HttpErrorResponse } from '@angular/common/http';
import { problemeDe } from '../api/erreur.util';
import { Probleme } from '../api/models';
import { CODES_CATALOGUE, ContexteDeblocage } from './catalogue-deblocage';

/**
 * Une erreur d'API prête à être affichée par `MessageDeblocage` (S-UI-3a) : le code du catalogue, la raison qui choisit la variante du message,
 * le contexte de l'écran (lien, rechargement) et, pour un code inconnu, le code brut réservé au détail « pour le support ».
 */
export interface ErreurMetier {
  /** Code du catalogue de déblocage ; `ERREUR_GENERIQUE` pour tout code inconnu (D-116). */
  code: string;
  raison?: string;
  contexte?: ContexteDeblocage;
  /** Code reçu du serveur quand il n'est pas au catalogue (montré seulement dans « Détails pour le support »). */
  codeBrut?: string;
}

export interface OptionsErreurMetier {
  /**
   * Raison, PAR CODE, que l'écran déduit quand le serveur n'en envoie pas : objet d'un conflit de version (`VERSION_CONFLICT: 'PEC'`),
   * reçu ou reste à charge nul (`DOCUMENT_NON_FACTURABLE`), ligne d'annulation (`PAIEMENT_DEJA_ANNULE`). Celle du serveur prime.
   */
  raisons?: Readonly<Record<string, string>>;
  contexte?: ContexteDeblocage;
}

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/**
 * S7a : le moyen de se débloquer d'une facture déjà déclarée est la déclaration elle-même (`declarationId` du serveur, validé comme identifiant : jamais une chaîne libre
 * dans un chemin) ; un bureau différent mène à la liste des déclarations pour en créer une. Le contexte fourni par l'écran prime.
 */
function contexteDeclaration(code: string, p: Probleme | null): ContexteDeblocage | undefined {
  if (code === 'BUREAU_DIFFERENT') return { cheminLien: '/declarations' };
  if ((code === 'FACTURE_DECLAREE' || code === 'FACTURE_DEJA_DECLAREE') && typeof p?.declarationId === 'string' && UUID.test(p.declarationId)) {
    return { cheminLien: `/declarations/${p.declarationId}` };
  }
  return undefined;
}

/** Transforme l'erreur d'un appel HTTP en erreur de déblocage. Ne lève jamais : tout cas non prévu donne le message générique. */
export function erreurMetierDe(err: unknown, options: OptionsErreurMetier = {}): ErreurMetier {
  const { raisons, contexte } = options;
  if (err instanceof HttpErrorResponse && err.status === 0) return { code: 'NETWORK', contexte };
  const p = problemeDe(err);
  const code = p?.code;
  if (code && CODES_CATALOGUE.includes(code)) {
    const duServeur = typeof p?.raison === 'string' ? p.raison : undefined;
    const deduit = contexteDeclaration(code, p);
    return { code, raison: duServeur ?? raisons?.[code], contexte: deduit ? { ...deduit, ...contexte } : contexte };
  }
  return { code: 'ERREUR_GENERIQUE', contexte, ...(code ? { codeBrut: code } : {}) };
}

/** Variante pour un code déjà extrait de la réponse (un dialogue qui renvoie `{ relire, raison }` à son parent). */
export function erreurMetierDeCode(code: string, raison?: string, contexte?: ContexteDeblocage): ErreurMetier {
  return CODES_CATALOGUE.includes(code) ? { code, raison, contexte } : { code: 'ERREUR_GENERIQUE', codeBrut: code, contexte };
}
