// Montants : toujours des ENTIERS de millimes (1 DT = 1000 millimes) et des points de base pour les taux (700 = 7 %).
// Aucun flottant : les conversions se font sur les chiffres de la saisie (ADR-009, contrat S6a).

/** Plafond d'un tarif (contrat : maximum 100 000 000 millimes = 100 000 DT), identique côté serveur. */
export const TARIF_MAX_MILLIMES = 100_000_000;

const SEPARATEUR_MILLIERS = ' ';

/** 15000 -> « 15,000 » ; chiffres latins, 3 décimales, milliers séparés par une espace fine insécable (même rendu en FR et en AR). */
export function formaterMillimes(millimes: number): string {
  const m = Math.round(millimes);
  const negatif = m < 0;
  const abs = Math.abs(m);
  const dinars = Math.floor(abs / 1000);
  const reste = abs % 1000;
  const groupes = String(dinars).replace(/\B(?=(\d{3})+(?!\d))/g, SEPARATEUR_MILLIERS);
  return `${negatif ? '-' : ''}${groupes},${String(reste).padStart(3, '0')}`;
}

/** 700 -> « 7 », 750 -> « 7,5 », 525 -> « 5,25 ». */
export function formaterBp(bp: number): string {
  const entier = Math.floor(bp / 100);
  const reste = bp % 100;
  if (reste === 0) return String(entier);
  return `${entier},${String(reste).padStart(2, '0').replace(/0$/, '')}`;
}

/** Nombre décimal saisi (virgule ou point) -> entier à `decimales` chiffres, ou null si le texte n'est pas un nombre positif propre. */
function parserDecimal(texte: string, decimales: number, suffixe: RegExp): number | null {
  const net = texte.replace(suffixe, '').replace(/[\s  ]/g, '');
  const m = /^(\d+)(?:[.,](\d+))?$/.exec(net);
  if (!m) return null;
  const fraction = m[2] ?? '';
  if (fraction.length > decimales) return null;
  const n = Number(m[1] + fraction.padEnd(decimales, '0'));
  return Number.isSafeInteger(n) ? n : null;
}

/** « 26,5 » ou « 26.500 DT » -> 26500 millimes ; null si vide ou invalide (au plus 3 décimales, jamais négatif). */
export function parserDt(texte: string): number | null {
  return parserDecimal(texte, 3, /dt\s*$/i);
}

/** « 7 » ou « 5,25 % » -> points de base (700, 525) ; null si vide ou invalide (au plus 2 décimales). */
export function parserPourcent(texte: string): number | null {
  return parserDecimal(texte, 2, /%\s*$/);
}
