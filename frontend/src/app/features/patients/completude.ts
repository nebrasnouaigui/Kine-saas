import { CHAMPS_MANQUANTS_CONNUS, ChampManquant } from '../../core/api/patient.models';

/**
 * Clé i18n d'un champ manquant renvoyé par le serveur (champsManquants). La règle de complétude reste côté back :
 * le front ne fait que traduire. Une valeur inconnue (futur serveur) n'a pas de clé : on l'affiche telle quelle.
 */
export function cleChampManquant(c: ChampManquant): string | null {
  return (CHAMPS_MANQUANTS_CONNUS as readonly string[]).includes(c) ? `completude.champ.${c}` : null;
}
