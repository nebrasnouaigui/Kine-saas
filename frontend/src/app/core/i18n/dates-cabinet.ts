/**
 * Dates affichées et saisies dans le fuseau du CABINET (E-7, plan S3 point 7), jamais celui du navigateur.
 * Les instants viennent du serveur en ISO 8601 UTC ; les « jours » sont des chaînes yyyy-MM-dd sans fuseau.
 */
export const FUSEAU_PAR_DEFAUT = 'Africa/Tunis';

export interface PartiesDate {
  annee: number;
  mois: number;
  jour: number;
  heure: number;
  minute: number;
  seconde: number;
}

const formateurs = new Map<string, Intl.DateTimeFormat>();

function formateur(fuseau: string): Intl.DateTimeFormat {
  let f = formateurs.get(fuseau);
  if (!f) {
    const options: Intl.DateTimeFormatOptions = {
      year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', second: '2-digit', hourCycle: 'h23',
    };
    try {
      f = new Intl.DateTimeFormat('fr-FR', { ...options, timeZone: fuseau });
    } catch {
      f = new Intl.DateTimeFormat('fr-FR', { ...options, timeZone: FUSEAU_PAR_DEFAUT }); // fuseau inconnu : repli sûr
    }
    formateurs.set(fuseau, f);
  }
  return f;
}

/** Composantes de l'instant dans le fuseau (chiffres latins, quelle que soit la langue de l'interface). */
export function partiesDe(d: Date, fuseau: string): PartiesDate {
  const p: Record<string, number> = {};
  for (const x of formateur(fuseau).formatToParts(d)) if (x.type !== 'literal') p[x.type] = Number(x.value);
  return { annee: p['year'], mois: p['month'], jour: p['day'], heure: p['hour'] % 24, minute: p['minute'], seconde: p['second'] };
}

const deux = (n: number): string => String(n).padStart(2, '0');

function enDate(valeur: string | Date | null | undefined): Date | null {
  if (!valeur) return null;
  const d = valeur instanceof Date ? valeur : new Date(valeur);
  return Number.isNaN(d.getTime()) ? null : d;
}

/** dd/MM/yyyy HH:mm[:ss] dans le fuseau du cabinet ; '-' si la valeur est absente ou invalide. */
export function formaterDate(valeur: string | Date | null | undefined, avecSecondes = false, fuseau: string = FUSEAU_PAR_DEFAUT): string {
  const d = enDate(valeur);
  if (!d) return '-';
  const p = partiesDe(d, fuseau);
  const base = `${deux(p.jour)}/${deux(p.mois)}/${p.annee} ${deux(p.heure)}:${deux(p.minute)}`;
  return avecSecondes ? `${base}:${deux(p.seconde)}` : base;
}

/** HH:mm dans le fuseau du cabinet. */
export function formaterHeure(valeur: string | Date | null | undefined, fuseau: string = FUSEAU_PAR_DEFAUT): string {
  const d = enDate(valeur);
  if (!d) return '-';
  const p = partiesDe(d, fuseau);
  return `${deux(p.heure)}:${deux(p.minute)}`;
}

/** Jour (yyyy-MM-dd) de l'instant dans le fuseau du cabinet ; chaîne vide si invalide. */
export function jourDe(valeur: string | Date | null | undefined, fuseau: string = FUSEAU_PAR_DEFAUT): string {
  const d = enDate(valeur);
  if (!d) return '';
  const p = partiesDe(d, fuseau);
  return `${p.annee}-${deux(p.mois)}-${deux(p.jour)}`;
}

/** Minutes écoulées depuis minuit (heure du cabinet) : sert à positionner un bloc. */
export function minutesDuJour(valeur: string | Date | null | undefined, fuseau: string = FUSEAU_PAR_DEFAUT): number {
  const d = enDate(valeur);
  if (!d) return 0;
  const p = partiesDe(d, fuseau);
  return p.heure * 60 + p.minute;
}

export function aujourdhuiCabinet(fuseau: string = FUSEAU_PAR_DEFAUT, maintenant: Date = new Date()): string {
  return jourDe(maintenant, fuseau);
}

/** Décalage (ms) du fuseau par rapport à UTC à cet instant. */
function decalageMs(instant: number, fuseau: string): number {
  const p = partiesDe(new Date(instant), fuseau);
  return Date.UTC(p.annee, p.mois - 1, p.jour, p.heure, p.minute, p.seconde) - instant;
}

/** Heure locale du cabinet (jour yyyy-MM-dd + heure HH:mm) vers l'instant UTC en ISO 8601 (corps des requêtes). */
export function versInstant(jour: string, heure: string, fuseau: string = FUSEAU_PAR_DEFAUT): string {
  const [a, m, j] = jour.split('-').map(Number);
  const [h, mi] = heure.split(':').map(Number);
  const naif = Date.UTC(a, m - 1, j, h, mi);
  const premier = naif - decalageMs(naif, fuseau);
  return new Date(naif - decalageMs(premier, fuseau)).toISOString();
}

const versUtc = (jour: string): number => {
  const [a, m, j] = jour.split('-').map(Number);
  return Date.UTC(a, m - 1, j);
};
const depuisUtc = (t: number): string => {
  const d = new Date(t);
  return `${d.getUTCFullYear()}-${deux(d.getUTCMonth() + 1)}-${deux(d.getUTCDate())}`;
};

export function ajouterJours(jour: string, n: number): string {
  return depuisUtc(versUtc(jour) + n * 86_400_000);
}

/** Lundi = 0 ... dimanche = 6. */
export function jourSemaine(jour: string): number {
  return (new Date(versUtc(jour)).getUTCDay() + 6) % 7;
}

export function lundiDe(jour: string): string {
  return ajouterJours(jour, -jourSemaine(jour));
}

/** Jour en toutes lettres selon la langue active (Intl) : « lundi 7 décembre ». */
export function formaterJourLong(jour: string, locale: string): string {
  return new Intl.DateTimeFormat(locale, { weekday: 'long', day: 'numeric', month: 'long', timeZone: 'UTC' }).format(new Date(versUtc(jour)));
}

/** Nom du jour de la semaine (Intl), lundi = 0. */
export function nomJourSemaine(indice: number, locale: string, format: 'long' | 'short' = 'long'): string {
  return new Intl.DateTimeFormat(locale, { weekday: format, timeZone: 'UTC' }).format(new Date(Date.UTC(2026, 0, 5 + indice)));
}
