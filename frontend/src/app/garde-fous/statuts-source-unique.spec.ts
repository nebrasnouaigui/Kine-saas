import { SRC, lire, sourcesApp } from '../../../scripts/garde-fous-lib.mjs';

/**
 * U3b.10, T10 : les états DÉRIVÉS (séance faite à encaisser, partielle, payée, hors accord, sans accord ; encaissement rien payé, partiel, payé, abandonné, rien à payer ;
 * accord et cycle de la PEC en mots) sont calculés à UN seul endroit : `core/statuts/`. Aucun écran ne les recalcule.
 * Le test lit les sources (grep) : un écran qui nomme un état dérivé, ou qui lit directement un libellé de `statut.*`, échoue.
 */
const ECRANS = sourcesApp().filter((f) => !f.startsWith('app/core/statuts/') && !/(^|\/)mock-[\w-]+\.ts$/.test(f));

const CODES_DERIVES = [
  'EFFECTUE_A_ENCAISSER', 'EFFECTUE_PARTIEL', 'EFFECTUE_PAYEE', 'EFFECTUE_HORS_ACCORD', 'EFFECTUE_SANS_ACCORD',
  'RIEN_PAYE', 'PAIEMENT_ANNULE', 'RIEN_A_PAYER', 'A_REGULARISER',
];

/** Les écrans qui AFFICHENT un statut et le module de `core/statuts` dont ils doivent dépendre. */
const IMPORTS_ATTENDUS: [string, string][] = [
  ['app/features/agenda/rdv-carte.component.ts', 'core/statuts/statut-seance'],
  ['app/core/layout/accueil.component.ts', 'core/statuts/statut-seance'],
  ['app/features/prise-en-charge/pec-statuts.component.ts', 'core/statuts/statut-pec'],
  ['app/features/prise-en-charge/pec-detail.component.ts', 'core/statuts/etapes-pec'],
  ['app/features/declaration/declaration-detail.component.ts', 'core/statuts/statut-declaration'],
  ['app/features/declaration/declarations-liste.component.ts', 'core/statuts/statut-declaration'],
  ['app/features/encaissement/encaissement-detail.component.ts', 'core/statuts/etapes-encaissement'],
  ['app/features/encaissement/encaissement-dialog.component.ts', 'core/statuts/etapes-encaissement'],
  ['app/features/encaissement/paiement-form.component.ts', 'core/statuts/etapes-encaissement'],
];

/**
 * Arithmétique de paiement hors `core/statuts` qui décide d'une ACTION ou d'un message (pas d'un libellé de statut) : dette connue (D-131), cliquet qui ne peut que baisser.
 * `<montant> <comparateur> 0` sur `totalPayeMillimes`, `soldeMillimes`, `resteAChargeMillimes`.
 */
const ARITHMETIQUE = /\b(totalPayeMillimes|soldeMillimes|resteAChargeMillimes)\s*(<=|>=|<|>|===|!==)\s*0\b/g;
const CLIQUET_ARITHMETIQUE: Record<string, number> = {
  'app/features/encaissement/encaissement-detail.component.ts': 2,
  'app/features/encaissement/encaissement-dialog.component.ts': 5,
  'app/features/encaissement/paiements-annules.ts': 1,
  'app/features/encaissement/raison-document.ts': 1,
};

describe('table unique des statuts : aucun écran ne recalcule un état dérivé (U3b.10)', () => {
  it.each(CODES_DERIVES)('le code dérivé « %s » n’apparaît que dans core/statuts', (code) => {
    const ailleurs = ECRANS.filter((f) => new RegExp(`['"\`]${code}['"\`]`).test(lire(f)));
    expect(ailleurs, `${code} nommé hors de core/statuts : ${ailleurs.join(', ')}`).toEqual([]);
  });

  it('aucun écran ne lit directement un libellé statut.seance.*, statut.encaissement.*, statut.pec.* ou statut.declaration.* : seul le module de statuts les nomme', () => {
    const fautifs = ECRANS.filter((f) => /['"`]statut\.(seance|encaissement|pec|declaration)\./.test(lire(f)));
    expect(fautifs, `libellés de statut lus hors de core/statuts : ${fautifs.join(', ')}`).toEqual([]);
  });

  it.each(IMPORTS_ATTENDUS)('%s importe %s', (fichier, module) => {
    expect(lire(fichier), `${fichier} doit appeler le module de statuts`).toMatch(new RegExp(`from '[./]*(core/)?${module.replace('core/', '').replace(/\//g, '\\/')}'`));
  });

  it('cliquet : l’arithmétique de paiement hors core/statuts ne grossit pas (D-131)', () => {
    const mesure: Record<string, number> = {};
    for (const f of ECRANS) {
      const n = [...lire(f).matchAll(ARITHMETIQUE)].length;
      if (n > 0) mesure[f] = n;
    }
    const exces = Object.entries(mesure).filter(([f, n]) => n > (CLIQUET_ARITHMETIQUE[f] ?? 0)).map(([f, n]) => `${f} : ${n} > ${CLIQUET_ARITHMETIQUE[f] ?? 0}`);
    expect(exces, `arithmétique de paiement ajoutée hors core/statuts : ${exces.join(' ; ')}`).toEqual([]);
  });

  it('cliquet : une valeur de référence trop haute est abaissée', () => {
    const perimees = Object.entries(CLIQUET_ARITHMETIQUE).filter(([f, n]) => [...lire(f).matchAll(ARITHMETIQUE)].length < n).map(([f]) => f);
    expect(perimees, `référence à abaisser : ${perimees.join(', ')}`).toEqual([]);
  });

  it('le détecteur voit bien un code dérivé et une comparaison de solde (garde-fou du garde-fou)', () => {
    expect(/['"`]EFFECTUE_PAYEE['"`]/.test("x === 'EFFECTUE_PAYEE'")).toBe(true);
    expect([...'a.soldeMillimes > 0 && b.totalPayeMillimes <= 0'.matchAll(ARITHMETIQUE)]).toHaveLength(2);
    expect(SRC).toContain('src');
  });
});
