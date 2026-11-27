import { problemeDe } from '../../core/api/erreur.util';
import { cleComptage } from '../../core/i18n/pluriel';
import { Compteurs, ProblemeHorsAccord, ProblemePec } from '../../core/api/pec.models';

/** Codes d'erreur de premier niveau que les écrans PEC savent traduire (error.<code>). */
export const CODES_ERREUR_PEC: readonly string[] = [
  'VALIDATION_ERROR', 'ACCES_REFUSE', 'RESSOURCE_INTROUVABLE', 'VERSION_CONFLICT', 'CSRF_INVALIDE', 'NON_AUTHENTIFIE', 'CRENEAU_OCCUPE',
  'CODE_PEC_DEJA_UTILISE', 'PEC_INCOMPLETE', 'PEC_REFUSEE', 'PEC_FIGEE', 'PEC_VERROUILLEE', 'TRANSITION_INTERDITE',
  'HORS_ACCORD_CONFIRMATION_REQUISE', 'RDV_DEJA_RATTACHE', 'PEC_FACTUREE', 'SEANCE_FACTUREE',
];

/** Renvoie le problème si c'est un 409 HORS_ACCORD_CONFIRMATION_REQUISE (avec nbHorsAccord), sinon null. */
export function horsAccordDe(err: unknown): ProblemeHorsAccord | null {
  const p = problemeDe(err);
  return p?.code === 'HORS_ACCORD_CONFIRMATION_REQUISE' ? (p as ProblemeHorsAccord) : null;
}

/** Champs de PEC_INCOMPLETE (à compléter) ou PEC_FIGEE (figés) ; liste vide pour tout autre problème. */
export function champsDe(err: unknown): string[] {
  const p = problemeDe(err) as ProblemePec | null;
  return p && (p.code === 'PEC_INCOMPLETE' || p.code === 'PEC_FIGEE') ? (p.champsManquants ?? []) : [];
}

/**
 * Alerte « N séances restantes » (S4-5) : le serveur décide (seuil unique, `alerte`) ; le client ne recalcule jamais.
 * Aucune alerte sans accord reçu (restantes nul) : un patient sans PEC n'en a donc jamais.
 */
export function alerteDe(c: Pick<Compteurs, 'alerte' | 'restantes'> | null | undefined): { cle: string; n: number } | null {
  if (!c || !c.alerte || c.restantes === null || c.restantes === undefined) return null;
  return { cle: c.restantes === 0 ? 'pec.alerteZero' : cleComptage('ui.comptage.seanceRestante', c.restantes), n: c.restantes };
}
