import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { SRC, extraireTestids, referenceActuelle } from '../../../scripts/garde-fous-lib.mjs';

/**
 * U1a.0(a), T1 et T2 : aucun `data-testid` ne disparaît (les e2e en dépendent). La référence est générée par `npm run testids:generer`
 * (qui ne fait qu'ajouter). Retirer une entrée de la référence est un acte de revue, à justifier dans le commit.
 */
const reference = readFileSync(join(SRC, 'testids.reference.txt'), 'utf8').split('\n').filter(Boolean);
const actuelle = new Set(referenceActuelle());

describe('garde-fou data-testid (U1a.0 a)', () => {
  it('T1 : chaque entrée de la référence est encore produite par un gabarit', () => {
    const disparus = reference.filter((e) => !actuelle.has(e));
    expect(disparus, `data-testid disparus des gabarits : ${disparus.join(', ')}`).toEqual([]);
  });

  it('T2 : chaque data-testid des gabarits est dans la référence (lancer npm run testids:generer pour ajouter les nouveaux)', () => {
    const connus = new Set(reference);
    const inconnus = [...actuelle].filter((e) => !connus.has(e));
    expect(inconnus, `data-testid absents de testids.reference.txt : ${inconnus.join(', ')}`).toEqual([]);
  });

  it('la référence est triée, sans doublon, et non vide (plus de 500 identifiants au départ)', () => {
    expect(reference.length).toBeGreaterThan(500);
    expect(new Set(reference).size).toBe(reference.length);
    expect(reference).toEqual([...reference].sort());
  });

  it("l'extraction reconnaît les formes statique, dynamique et propriété de menu", () => {
    const { exacts, prefixes } = extraireTestids(`<a data-testid="a-b"></a><i [attr.data-testid]="'ligne-' + x.id"></i> { testid: 'menu-z' }`);
    expect([...exacts].sort()).toEqual(['a-b', 'menu-z']);
    expect([...prefixes]).toEqual(['ligne-']);
  });

  it("S-UI-3a : l'extraction reconnaît l'entrée testid=\"x\" d'un composant commun, sans confondre avec data-testid", () => {
    const { exacts } = extraireTestids(`<app-erreur-metier [erreur]="e" testid="agenda-erreur-action" /><b data-testid="b-c"></b>`);
    expect([...exacts].sort()).toEqual(['agenda-erreur-action', 'b-c']);
  });

  it("S-UI-2 : un testid construit en TypeScript (`testid: 'rdv-action-' + id`) est un préfixe, un testid littéral reste exact", () => {
    const { exacts, prefixes } = extraireTestids(`{ id: 'a', testid: 'rdv-action-' + s + '-' + r.id } { testid: 'menu-z' }`);
    expect([...prefixes]).toEqual(['rdv-action-']);
    expect([...exacts]).toEqual(['menu-z']);
  });

  it('les identifiants que les e2e utilisent sur le shell sont dans la référence', () => {
    for (const id of ['menu-agenda', 'menu-patients', 'menu-caisse', 'menu-impayes', 'menu-utilisateurs', 'menu-audit', 'menu-parametres', 'menu-accueil', 'menu', 'deconnexion', 'utilisateur-courant', 'langue-bascule', 'bandeau-fictif', 'accueil-titre', 'connexion-erreur']) {
      expect(reference, id).toContain(id);
    }
  });
});
