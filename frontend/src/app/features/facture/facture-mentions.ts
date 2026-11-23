import { FacturePec } from '../../core/api/facture-pec.models';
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
/**
 * Mentions de la FACTURE CNAM et de son avoir (S6b) : PROVISOIRES comme les précédentes (QO-42a : mentions obligatoires, n° d'affiliation et nom de
 * l'assuré exigés ou non, à confirmer par écrit par le comptable avant la première facture réelle). Même fichier, mêmes clés `facture.mention.*` et
 * `facturePec.mention.*`. Le PEC, la période, le nombre de séances et la base sont des CHAMPS de la facture (données figées), la mention de base
 * rappelle ce que le montant représente (part CNAM ou total). La base inconnue retombe sur la base par défaut (PART_CNAM).
 */
export const MENTIONS_FACTURE_PEC_PROVISOIRES = (f: Pick<FacturePec, 'type' | 'base'>): string[] =>
  f.type === 'AVOIR'
    ? ['facturePec.mention.avoir', 'facture.mention.devise']
    : [`facturePec.mention.base.${f.base === 'TOTAL' ? 'TOTAL' : 'PART_CNAM'}`, 'facture.mention.tva', 'facture.mention.devise'];
