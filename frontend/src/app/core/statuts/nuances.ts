import { NomIcone } from '../../shared/ui/icones';

/**
 * Les 5 nuances sémantiques (légende de workflows-metier.md section 0, ADR-030 décision 1) : neutre, en cours (`cours`), succès, attention, erreur.
 * Les jetons CSS correspondants sont `--kine-<nuance>-fond|texte|bord`. La couleur ne porte jamais seule l'information : chaque nuance a son icône.
 */
export const NUANCES = ['neutre', 'cours', 'succes', 'attention', 'erreur'] as const;
export type Nuance = (typeof NUANCES)[number];

export const ICONE_PAR_NUANCE: Record<Nuance, NomIcone> = {
  neutre: 'cercle',
  cours: 'encours',
  succes: 'coche',
  attention: 'alerte',
  erreur: 'erreur',
};

export const estNuance = (v: unknown): v is Nuance => typeof v === 'string' && (NUANCES as readonly string[]).includes(v);
