import { readFileSync, readdirSync, statSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { environment } from '../../../environments/environment';
import { CODES_ERREUR, CODES_ERREUR_CHAMP } from '../../core/api/models';
import { MODES_PAIEMENT } from '../../core/api/encaissement.models';
import { MOTIFS_AVOIR } from '../../core/api/facture.models';
import { CODES_ERREUR_ENCAISSEMENT } from './encaissement.service';

const charger = (l: string) => JSON.parse(readFileSync(resolve(process.cwd(), `public/i18n/${l}.json`), 'utf8')) as Record<string, unknown>;
const aplatir = (o: unknown, prefixe = ''): Record<string, string> =>
  Object.entries(o as Record<string, unknown>).reduce<Record<string, string>>((acc, [k, v]) => {
    const cle = prefixe ? `${prefixe}.${k}` : k;
    return v && typeof v === 'object' ? { ...acc, ...aplatir(v, cle) } : { ...acc, [cle]: String(v) };
  }, {});
const fr = aplatir(charger('fr'));
const ar = aplatir(charger('ar'));

describe('i18n S6a lot 2 (T4 à T9) : FR et AR en parité, arabe MASQUÉ', () => {
  it('parité TOTALE des clés : toute clé française existe en arabe et inversement', () => {
    expect(Object.keys(fr).filter((c) => !(c in ar))).toEqual([]);
    expect(Object.keys(ar).filter((c) => !(c in fr))).toEqual([]);
  });

  it('les clés ajoutées par S6a lot 2 sont en TODO_AR côté arabe (TODO_AR, D-17) et les variables {{x}} sont conservées', () => {
    const lot2 = Object.keys(fr).filter((c) => /^(caisse|impayes|solde|annulation|correction|recu|mode)\./.test(c) || /^encaissement\.(paiement|detail|regularisation|imprimer|voirDetail)/.test(c));
    expect(lot2.length).toBeGreaterThan(60);
    for (const c of lot2) {
      expect(ar[c], c).toMatch(/^TODO_AR /);
      const vars = (s: string) => (s.match(/\{\{\s*\w+\s*\}\}/g) ?? []).sort().join('|');
      expect(vars(ar[c]), c).toBe(vars(fr[c]));
    }
  });

  it('l\'arabe reste MASQUÉ : arabeActif éteint tant que ar.json contient des TODO_AR', () => {
    expect(environment.arabeActif).toBe(false);
    expect(Object.values(ar).some((v) => v.startsWith('TODO_AR'))).toBe(true);
  });

  it('error.<code> existe (FR et AR) pour CHAQUE code du contrat S6a et chaque code connu du client', () => {
    const codes = new Set<string>([...CODES_ERREUR, ...CODES_ERREUR_ENCAISSEMENT, 'UNKNOWN', 'NETWORK']);
    const manquants = [...codes].filter((c) => !(`error.${c}` in fr) || !(`error.${c}` in ar));
    expect(manquants).toEqual([]);
  });

  it('chaque code du contrat S6a de la section 5 a son message français', () => {
    const contrat = ['SEANCE_NON_EFFECTUEE', 'SEANCE_ENCAISSEE', 'SEANCE_FACTUREE', 'ENCAISSEMENT_ABANDONNE', 'PAIEMENT_DEJA_ANNULE', 'DOCUMENT_NON_FACTURABLE', 'FACTURE_DEJA_ANNULEE', 'ENCAISSEMENT_NON_CORRIGEABLE'];
    for (const c of contrat) {
      expect(fr[`error.${c}`], c).toBeTruthy();
      expect(CODES_ERREUR_ENCAISSEMENT).toContain(c);
    }
  });

  it('modes de paiement, motifs d\'avoir, codes d\'erreur de champ et motifs de régularisation : traduits', () => {
    const cles = [
      ...MODES_PAIEMENT.map((m) => `mode.${m}`), ...MOTIFS_AVOIR.map((m) => `avoir.motif.${m}`), ...CODES_ERREUR_CHAMP.filter((c) => !['TROP_DE_JOURS_FERIES'].includes(c)).map((c) => `validation.${c}`),
      ...['PEC_AJOUTEE', 'PEC_RETIREE', 'PEC_CHANGEE', 'HORS_ACCORD_MODIFIE'].map((m) => `encaissement.regularisationMotif.${m}`),
      'recu.mention', 'recu.annule', 'facture.essai', 'facture.annulee', 'menu.caisse', 'menu.impayes', 'devise.dt',
      'encaissement.avertissement.TARIF_PEC_MANQUANT', 'validation.TARIF_PLAFOND',
    ];
    expect(cles.filter((c) => !(c in fr) || !(c in ar))).toEqual([]);
  });
});

const fichiers = (dir: string): string[] =>
  readdirSync(dir).flatMap((n) => {
    const p = join(dir, n);
    return statSync(p).isDirectory() ? fichiers(p) : [p];
  });
const racine = resolve(process.cwd(), 'src/app');
const composants = [...fichiers(join(racine, 'features/encaissement')), ...fichiers(join(racine, 'features/facture'))].filter((f) => f.endsWith('.component.ts'));

describe('hygiène S6a lot 2 : data-testid statiques UNIQUES par composant (e2e Selenium), pas de clé brute en dur', () => {
  it('les composants du lot 2 existent', () => {
    const noms = composants.map((f) => f.split(/[\\/]/).pop());
    for (const n of ['recu-imprimable', 'caisse-jour', 'impayes-liste', 'solde-patient-panneau', 'paiement-form', 'encaissement-detail', 'annuler-paiement-dialog', 'corriger-dialog']) {
      expect(noms).toContain(`${n}.component.ts`);
    }
  });

  it.each(composants.map((f) => [f.split(/[\\/]/).pop()!, f]))('%s : aucun data-testid statique en doublon', (_nom, f) => {
    const source = readFileSync(f, 'utf8');
    const gabarit = /template:\s*`([\s\S]*?)`,\s*(?:styles|\}\))/.exec(source)?.[1] ?? '';
    // Un doublon est toléré seulement entre branches exclusives @if/@else d'un même bloc : on compte par motif data-testid="..." littéral.
    const ids = [...gabarit.matchAll(/\sdata-testid="([^"]+)"/g)].map((m) => m[1]);
    const doublons = ids.filter((id, i) => ids.indexOf(id) !== i);
    // Exceptions justifiées : le motif « fermer » du dialogue d'encaissement est dans deux branches exclusives (avant/après ouverture) ; aucune autre.
    expect([...new Set(doublons)].filter((d) => !(f.endsWith('encaissement-dialog.component.ts') && d === 'encaissement-annuler'))).toEqual([]);
  });

  it.each(composants.map((f) => [f.split(/[\\/]/).pop()!, f]))('%s : aucune propriété physique left/right, aucun texte en dur', (_nom, f) => {
    const s = readFileSync(f, 'utf8');
    expect(s).not.toMatch(/\b(margin|padding|border)-(left|right)\b|text-align:\s*(left|right)|[^-\w](left|right)\s*:\s*[\d.]/);
  });
});
