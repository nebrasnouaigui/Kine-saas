import { CentreCnam } from '../../core/api/referentiel.models';

/** Minuscules, sans accents ni espaces superflus : la recherche ne tient compte ni de la casse ni des accents (S4-18). */
export const normaliser = (s: string): string =>
  s.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase().replace(/\s+/g, ' ').trim();

/** Option du sélecteur : « 13 – Ben Arous ». */
export const libelleBureau = (c: Pick<CentreCnam, 'code' | 'nom'>): string => `${c.code} – ${c.nom}`;

/** Bureaux dont le code OU le nom contient la saisie (insensible à la casse et aux accents) ; saisie vide = tous. */
export function filtrerBureaux(centres: readonly CentreCnam[], saisie: string): CentreCnam[] {
  const q = normaliser(saisie);
  if (!q) return [...centres];
  return centres.filter((c) => c.code.includes(q) || normaliser(c.nom).includes(q));
}
