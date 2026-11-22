import { Facture } from '../../core/api/facture.models';

/**
 * MENTIONS DU DOCUMENT : PROVISOIRES (QO-42, contenu légal à confirmer par écrit par le comptable avant tout usage réel).
 * UN SEUL endroit : toute modification du contenu légal passe par ce fichier et par les clés `facture.mention.*` de fr.json et ar.json.
 * Le front ne porte que des CLÉS i18n ; le serveur ne livre que des données figées à l'émission.
 */
export const MENTIONS_FACTURE_PROVISOIRES = (f: Pick<Facture, 'type'>): string[] =>
  f.type === 'AVOIR'
    ? ['facture.mention.avoir', 'facture.mention.devise']
    : ['facture.mention.tva', 'facture.mention.devise'];

/** Avertissement affiché sous les mentions tant que QO-42 n'est pas levée. */
export const CLE_MENTIONS_PROVISOIRES = 'facture.mention.provisoires';
