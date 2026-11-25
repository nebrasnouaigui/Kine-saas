/**
 * Registre des icônes (ADR-030 décision 4) : formes SVG sur une grille de 24, dessinées au trait (stroke = currentColor).
 * Ni police d'icônes, ni mat-icon, ni fichier image : un test interdit les trois (garde-fou pas-de-police-icones).
 * Formes : `p` = chemin, `c` = cercle [cx, cy, r, plein?], `r` = rectangle [x, y, largeur, hauteur, rayon].
 */
export type Forme = { p: string } | { c: readonly [number, number, number, boolean?] } | { r: readonly [number, number, number, number, number] };

export const ICONES = {
  horloge: [{ c: [12, 12, 9] }, { p: 'M12 7v5l3 2' }],
  coche: [{ p: 'M5 12.5l4.5 4.5L19 7.5' }],
  alerte: [{ p: 'M12 3l10 18H2z' }, { p: 'M12 10v5M12 18v.5' }],
  erreur: [{ c: [12, 12, 9] }, { p: 'M9 9l6 6M15 9l-6 6' }],
  info: [{ c: [12, 12, 9] }, { p: 'M12 11v6M12 7.5v.5' }],
  piece: [{ c: [12, 12, 9] }, { p: 'M14.5 9.5c-.5-1-1.5-1.5-2.5-1.5-1.5 0-2.5.8-2.5 2s1 1.7 2.5 2 2.5.8 2.5 2-1 2-2.5 2c-1 0-2-.5-2.5-1.5M12 6.5V8M12 16v1.5' }],
  agenda: [{ r: [3, 5, 18, 16, 2] }, { p: 'M3 10h18M8 3v4M16 3v4' }],
  patients: [{ c: [9, 8, 3.5] }, { p: 'M2.5 20c0-3.5 3-6 6.5-6s6.5 2.5 6.5 6M16 5a3 3 0 010 6M18 14c2 .7 3.5 2.7 3.5 6' }],
  plus: [{ c: [5, 12, 1.5] }, { c: [12, 12, 1.5] }, { c: [19, 12, 1.5] }],
  aide: [{ c: [12, 12, 9] }, { p: 'M9.5 9.5a2.5 2.5 0 114 2c-.8.6-1.5 1-1.5 2M12 17v.5' }],
  chevron: [{ p: 'M9 5l7 7-7 7' }],
  retour: [{ p: 'M15 5l-7 7 7 7' }],
  fermer: [{ p: 'M6 6l12 12M18 6L6 18' }],
  ouvrir: [{ p: 'M14 4h6v6M20 4l-9 9M18 14v5a1 1 0 01-1 1H5a1 1 0 01-1-1V7a1 1 0 011-1h5' }],
  impayes: [{ p: 'M4 4h16v16l-3-2-2.5 2L12 18l-2.5 2L7 18l-3 2z' }, { p: 'M8 9h8M8 13h5' }],
  journal: [{ p: 'M6 3h9l4 4v14H6z' }, { p: 'M9 12h7M9 16h7' }],
  parametres: [{ c: [12, 12, 3] }, { p: 'M12 2v3M12 19v3M2 12h3M19 12h3M5 5l2 2M17 17l2 2M19 5l-2 2M7 17l-2 2' }],
  deconnexion: [{ p: 'M10 4H5v16h5M15 8l4 4-4 4M19 12H9' }],
  cadenas: [{ r: [5, 11, 14, 10, 2] }, { p: 'M8 11V8a4 4 0 018 0v3' }],
  recherche: [{ c: [11, 11, 7] }, { p: 'M16 16l5 5' }],
  cercle: [{ c: [12, 12, 8] }],
  oeil: [{ p: 'M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12z' }, { c: [12, 12, 3] }],
  oeilBarre: [{ p: 'M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12z' }, { c: [12, 12, 3] }, { p: 'M4 4l16 16' }],
  encours: [{ c: [12, 12, 8] }, { c: [12, 12, 3, true] }],
} as const satisfies Record<string, readonly Forme[]>;

export type NomIcone = keyof typeof ICONES;
export const NOMS_ICONES = Object.keys(ICONES) as NomIcone[];
