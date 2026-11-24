import { lire } from '../../../scripts/garde-fous-lib.mjs';

/**
 * U1a.2, T3 : contraste WCAG des jetons. Le test LIT src/styles/_tokens.scss (aucune valeur recopiée ici) et fait foi sur les valeurs de départ de l'ADR-030.
 * Texte >= 4,5:1 sur son fond ; bordure et icône d'état >= 3:1 sur le fond de la nuance ET sur le fond de la page.
 */
const SEUIL_TEXTE = 4.5;
const SEUIL_BORD = 3;
const NUANCES = ['neutre', 'cours', 'succes', 'attention', 'erreur'] as const;

function jetons(): Map<string, string> {
  const m = new Map<string, string>();
  for (const x of lire('styles/_tokens.scss').matchAll(/--kine-([a-z0-9-]+):\s*(#[0-9A-Fa-f]{6})\b/g)) m.set(x[1], x[2].toUpperCase());
  return m;
}

function luminance(hex: string): number {
  const c = [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16) / 255).map((v) => (v <= 0.03928 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4));
  return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
}
function contraste(a: string, b: string): number {
  const [l1, l2] = [luminance(a), luminance(b)].sort((x, y) => y - x);
  return (l1 + 0.05) / (l2 + 0.05);
}

interface Paire {
  nom: string;
  avant: string;
  arriere: string;
  seuil: number;
}
const paires: Paire[] = [
  ...NUANCES.flatMap((n) => [
    { nom: `${n} : texte sur fond de nuance`, avant: `${n}-texte`, arriere: `${n}-fond`, seuil: SEUIL_TEXTE },
    { nom: `${n} : bord sur fond de nuance`, avant: `${n}-bord`, arriere: `${n}-fond`, seuil: SEUIL_BORD },
    { nom: `${n} : bord sur fond de page`, avant: `${n}-bord`, arriere: 'page', seuil: SEUIL_BORD },
    { nom: `${n} : texte sur la surface blanche`, avant: `${n}-texte`, arriere: 'surface', seuil: SEUIL_TEXTE },
  ]),
  { nom: 'texte sur surface', avant: 'texte', arriere: 'surface', seuil: SEUIL_TEXTE },
  { nom: 'texte sur page', avant: 'texte', arriere: 'page', seuil: SEUIL_TEXTE },
  { nom: 'texte secondaire sur surface', avant: 'texte-secondaire', arriere: 'surface', seuil: SEUIL_TEXTE },
  { nom: 'texte secondaire sur page', avant: 'texte-secondaire', arriere: 'page', seuil: SEUIL_TEXTE },
  { nom: 'bord de composant sur surface', avant: 'bord', arriere: 'surface', seuil: SEUIL_BORD },
  { nom: 'bord de composant sur page', avant: 'bord', arriere: 'page', seuil: SEUIL_BORD },
  { nom: 'anneau de focus sur surface', avant: 'focus', arriere: 'surface', seuil: SEUIL_BORD },
  { nom: 'anneau de focus sur page', avant: 'focus', arriere: 'page', seuil: SEUIL_BORD },
  { nom: 'primaire (texte de lien) sur surface', avant: 'primaire', arriere: 'surface', seuil: SEUIL_TEXTE },
  { nom: 'texte sur bouton principal', avant: 'sur-primaire', arriere: 'primaire', seuil: SEUIL_TEXTE },
  { nom: 'impression : texte sur fond', avant: 'imprime-texte', arriere: 'imprime-fond', seuil: SEUIL_TEXTE },
];

describe('garde-fou contraste des jetons (U1a.2)', () => {
  const j = jetons();

  it.each(paires)('$nom >= $seuil:1', ({ avant, arriere, seuil }) => {
    const a = j.get(avant);
    const b = j.get(arriere);
    expect(a, `jeton --kine-${avant} introuvable dans _tokens.scss`).toBeDefined();
    expect(b, `jeton --kine-${arriere} introuvable dans _tokens.scss`).toBeDefined();
    expect(contraste(a!, b!), `--kine-${avant} (${a}) sur --kine-${arriere} (${b})`).toBeGreaterThanOrEqual(seuil);
  });

  it('toute nuance déclarée dans les jetons a ses trois valeurs ET ses paires de contraste ci-dessus (ajouter une nuance sans paire échoue)', () => {
    const nuancesDeclarees = new Set([...j.keys()].map((k) => /^(.+)-(fond|texte|bord)$/.exec(k)?.[1]).filter((n): n is string => !!n && n !== 'imprime'));
    nuancesDeclarees.delete('page');
    expect([...nuancesDeclarees].sort()).toEqual([...NUANCES].sort());
    for (const n of nuancesDeclarees) for (const p of ['fond', 'texte', 'bord']) expect(j.has(`${n}-${p}`), `--kine-${n}-${p} manquant`).toBe(true);
  });

  it('les cinq nuances de la légende de workflows-metier.md section 0 sont toutes présentes', () => {
    for (const n of NUANCES) expect(j.has(`${n}-fond`) && j.has(`${n}-texte`) && j.has(`${n}-bord`), n).toBe(true);
  });

  it('la formule WCAG est juste : noir sur blanc = 21, identique = 1', () => {
    expect(contraste('#000000', '#FFFFFF')).toBeCloseTo(21, 5);
    expect(contraste('#777777', '#777777')).toBeCloseTo(1, 5);
  });

  it('une valeur trop claire est refusée (le test détecte une paire sous le seuil)', () => {
    expect(contraste('#BBBBBB', '#FFFFFF')).toBeLessThan(SEUIL_TEXTE);
  });
});
