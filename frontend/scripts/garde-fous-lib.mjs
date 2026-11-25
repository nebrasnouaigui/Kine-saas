// Outils partagés par les garde-fous (specs) et les scripts de génération. Hors bundle : jamais importé par l'application.
import { existsSync, readdirSync, readFileSync, statSync } from 'node:fs';
import { join, relative, sep } from 'node:path';

/** Racine du projet front (le dossier qui contient `src`) : les commandes npm et ng test s'exécutent depuis là. */
export const RACINE = process.cwd();
export const SRC = join(RACINE, 'src');

/** Tous les fichiers sous `dossier` dont le nom passe `filtre`, chemins relatifs à `src`, séparateur `/`. */
export function fichiers(dossier, filtre) {
  const sortie = [];
  const parcourir = (d) => {
    for (const nom of readdirSync(d)) {
      const complet = join(d, nom);
      if (statSync(complet).isDirectory()) parcourir(complet);
      else if (filtre(nom)) sortie.push(relative(SRC, complet).split(sep).join('/'));
    }
  };
  parcourir(dossier);
  return sortie.sort();
}

export const lire = (cheminRelatifASrc) => readFileSync(join(SRC, cheminRelatifASrc), 'utf8');

/** Gabarits et code de l'application : tout `.ts` sous src/app hors specs et hors données de test. */
export const sourcesApp = () =>
  fichiers(join(SRC, 'app'), (n) => n.endsWith('.ts') && !n.endsWith('.spec.ts')).filter((f) => !f.startsWith('app/testing/'));

/** Fichiers de style : `.scss` et `.ts` (styles en ligne), tests exclus. */
export const sourcesStyle = () => [...fichiers(SRC, (n) => n.endsWith('.scss')), ...sourcesApp()];

/**
 * Identifiants de test produits par un fichier. `exacts` : `data-testid="x"`, entrées `testid="x"` d'un composant commun et propriétés `testid: 'x'`.
 * `prefixes` : `[attr.data-testid]="'prefixe-' + ..."` (texte avant la première interpolation).
 */
export function extraireTestids(texte) {
  const exacts = new Set();
  const prefixes = new Set();
  for (const m of texte.matchAll(/data-testid="([^"{]+)"/g)) exacts.add(m[1]);
  // `testid: 'x'` est exact ; `testid: 'prefixe-' + id` (action construite en TypeScript, S-UI-2) est un PRÉFIXE, comme `[attr.data-testid]="'prefixe-' + id"`.
  for (const m of texte.matchAll(/\btestid:\s*'([^']+)'(?!\s*\+)/g)) exacts.add(m[1]);
  for (const m of texte.matchAll(/\btestid:\s*'([^']*)'\s*\+/g)) prefixes.add(m[1]);
  // S-UI-3a : entrée `testid="x"` d'un composant commun (ErreurMetier, MessageDeblocage), qui la recopie en data-testid sur son conteneur.
  for (const m of texte.matchAll(/(?<![-\w])testid="([^"{]+)"/g)) exacts.add(m[1]);
  for (const m of texte.matchAll(/\[attr\.data-testid\]="\s*'([^']*)'\s*\+/g)) prefixes.add(m[1]);
  for (const m of texte.matchAll(/\[attr\.data-testid\]="\s*'([^']+)'\s*"/g)) exacts.add(m[1]);
  return { exacts, prefixes };
}

/** Référence complète : exacts en clair, préfixes suffixés d'une étoile. */
export function referenceActuelle() {
  const toutes = new Set();
  // Les extraits de code du catalogue /ui sont de la documentation (chaînes TypeScript), pas des gabarits : leurs `testid="..."` ne sont pas des identifiants.
  for (const f of sourcesApp().filter((x) => !x.endsWith('catalogue-exemples.ts'))) {
    const { exacts, prefixes } = extraireTestids(lire(f));
    exacts.forEach((e) => toutes.add(e));
    prefixes.forEach((p) => toutes.add(`${p}*`));
  }
  return [...toutes].sort();
}

/** Les parties « style » d'un fichier : `.scss` entier, ou blocs `styles:` et attributs `style="..."` d'un `.ts`. */
export function partiesStyle(fichier, texte) {
  if (fichier.endsWith('.scss')) return [texte];
  const blocs = [];
  for (const m of texte.matchAll(/styles:\s*`([\s\S]*?)`/g)) blocs.push(m[1]);
  for (const m of texte.matchAll(/styles:\s*\[\s*`([\s\S]*?)`\s*\]/g)) blocs.push(m[1]);
  for (const m of texte.matchAll(/\sstyle="([^"]*)"/g)) blocs.push(m[1]);
  return blocs;
}

const RE_COULEUR = /#[0-9a-fA-F]{3,8}\b|\b(?:rgba?|hsla?)\(/g;
const RE_PHYSIQUE = [
  /\bmargin-(?:left|right)\b/g,
  /\bpadding-(?:left|right)\b/g,
  /\bborder-(?:left|right)\b/g,
  /\btext-align:\s*(?:left|right)\b/g,
  /\bfloat:/g,
  /(?:^|[\s;{])(?:left|right)\s*:/gm,
];

/** Couleurs littérales : `.scss` entier ; pour un `.ts`, styles en ligne et attributs SVG fill/stroke. */
export function compterCouleurs(fichier, texte) {
  const blocs = partiesStyle(fichier, texte);
  if (!fichier.endsWith('.scss')) for (const m of texte.matchAll(/\b(?:fill|stroke)="(#[^"]*)"/g)) blocs.push(m[1]);
  return blocs.reduce((n, b) => n + (b.match(RE_COULEUR) ?? []).length, 0);
}

export function compterPhysiques(fichier, texte) {
  return partiesStyle(fichier, texte).reduce((n, b) => n + RE_PHYSIQUE.reduce((k, re) => k + (b.match(re) ?? []).length, 0), 0);
}

export function mesurerTout(compteur, exclure = () => false) {
  const resultat = {};
  for (const f of sourcesStyle()) {
    if (exclure(f)) continue;
    const n = compteur(f, lire(f));
    if (n > 0) resultat[f] = n;
  }
  return resultat;
}

/** Poids initial : somme des fichiers appelés par index.html (scripts, préchargements, feuilles de style), en octets. */
export function poidsInitial(dossierNavigateur) {
  const html = readFileSync(join(dossierNavigateur, 'index.html'), 'utf8');
  const refs = new Set();
  for (const m of html.matchAll(/<(?:script|link)\b[^>]*?\b(?:src|href)="([^"]+\.(?:js|css))"[^>]*>/g)) refs.add(m[1]);
  // Fermeture transitive des imports STATIQUES (`from "./chunk-X.js"`, `import"./chunk-X.js"`) : les imports dynamiques `import("...")` sont paresseux.
  const aVisiter = [...refs];
  const vus = new Set();
  let total = 0;
  const mesures = [];
  while (aVisiter.length) {
    const ref = aVisiter.pop();
    if (vus.has(ref)) continue;
    vus.add(ref);
    const chemin = join(dossierNavigateur, ref);
    if (!existsSync(chemin)) continue;
    const taille = statSync(chemin).size;
    total += taille;
    mesures.push({ ref, taille });
    if (ref.endsWith('.js')) {
      const code = readFileSync(chemin, 'utf8');
      for (const m of code.matchAll(/(?:\bfrom\s*|\bimport\s*)"\.\/([^"]+\.js)"/g)) aVisiter.push(m[1]);
    }
  }
  return { total, fichiers: mesures };
}
