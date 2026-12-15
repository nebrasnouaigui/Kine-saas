import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { SRC } from '../../../scripts/garde-fous-lib.mjs';

/**
 * U3b.8, T8 : « AUCUN autre texte de document n'est changé » (contenu légal en attente du comptable, QO-42, D-57, D-73).
 * `documents-legaux.reference.json` est la photographie, prise AVANT S-UI-3b, des textes imprimés du mémoire, de la facture, de l'avoir, de la facture CNAM et du reçu
 * (clés `facture.*`, `facturePec.*`, `memoire.*`, `recu.*`, `mode.*`, motifs d'avoir). Tout texte de la référence doit être retrouvé IDENTIQUE dans fr.json,
 * sauf les trois phrases de comptage de D-C6 (pluriel correct, deux formes une / plusieurs). Ajouter une clé reste permis (D-C9 : cabinet et PEC sur le reçu).
 */
type Json = { [k: string]: string | Json };
const fr = JSON.parse(readFileSync(join(SRC, '..', 'public', 'i18n', 'fr.json'), 'utf8')) as Json;
const reference = JSON.parse(readFileSync(join(SRC, 'app', 'garde-fous', 'documents-legaux.reference.json'), 'utf8')) as Record<string, string>;

const lire = (json: Json, cle: string): string | Json | undefined => cle.split('.').reduce<string | Json | undefined>((o, p) => (o && typeof o === 'object' ? o[p] : undefined), json);

/** Seules clés autorisées à changer : phrases de comptage (D-C6), remplacées par `<clé>.une` et `<clé>.plusieurs`. */
export const COMPTAGES_D_C6 = ['memoire.frequenceValeur', 'memoire.horsAccordNonIncluses', 'memoire.pret'];

describe('textes légaux des documents inchangés (U3b.8)', () => {
  it('la référence porte les textes imprimés (au moins 60 clés), dont les mentions provisoires', () => {
    expect(Object.keys(reference).length).toBeGreaterThanOrEqual(60);
    expect(reference['facture.mention.provisoires']).toContain('validé par un comptable');
    expect(reference['recu.mention']).toContain('ne tient pas lieu de facture');
    expect(reference['facturePec.mention.avoir']).toBeTruthy();
  });

  it.each(Object.entries(reference).filter(([cle]) => !COMPTAGES_D_C6.includes(cle)))('%s : texte identique à la référence', (cle, texte) => {
    expect(lire(fr, cle), `le texte de document « ${cle} » a changé : contenu légal, seul le comptable le modifie`).toBe(texte);
  });

  it.each(COMPTAGES_D_C6)('%s : seule la forme de comptage change (une et plusieurs, sans « (s) »), le reste de la phrase est conservé', (cle) => {
    const forme = lire(fr, cle);
    expect(typeof forme, `${cle} doit devenir { une, plusieurs }`).toBe('object');
    const { une, plusieurs } = forme as { une: string; plusieurs: string };
    for (const t of [une, plusieurs]) {
      expect(t).toContain('{{n}}');
      expect(t).not.toMatch(/\(s\)/);
    }
    // le début de chaque phrase reste celui de la référence (rien d'autre n'est réécrit)
    const debut = reference[cle].split('{{n}}')[0];
    expect(une.startsWith(debut), cle).toBe(true);
    expect(plusieurs.startsWith(debut), cle).toBe(true);
  });

  it('le mémoire dit « 10 séances effectuées » (D-C6) et « 1 séance effectuée » au singulier', () => {
    const pret = lire(fr, 'memoire.pret') as { une: string; plusieurs: string };
    expect(pret.plusieurs.replace('{{n}}', '10')).toBe('Mémoire prêt : 10 séances effectuées.');
    expect(pret.une.replace('{{n}}', '1')).toBe('Mémoire prêt : 1 séance effectuée.');
  });

  it('le détecteur voit bien un texte modifié (garde-fou du garde-fou)', () => {
    expect(lire({ a: { b: 'x' } }, 'a.b')).toBe('x');
    expect(lire({ a: { b: 'x' } }, 'a.c')).toBeUndefined();
  });
});
