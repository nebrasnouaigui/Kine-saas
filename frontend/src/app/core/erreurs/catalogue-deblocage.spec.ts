import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import { CATALOGUE_DEBLOCAGE, CODES_CATALOGUE, cleDeblocage, resoudreEntree } from './catalogue-deblocage';

const lire = (langue: 'fr' | 'ar'): Record<string, unknown> => JSON.parse(readFileSync(resolve(process.cwd(), `public/i18n/${langue}.json`), 'utf8')) as Record<string, unknown>;
const chemin = (o: unknown, cle: string): unknown => cle.split('.').reduce<unknown>((acc, p) => (acc && typeof acc === 'object' ? (acc as Record<string, unknown>)[p] : undefined), o);

/** Les 24 codes de l'index de `workflows-metier.md` section 3 (liste recopiée à la main : le test ne dépend pas du code testé). */
const INDEX_WORKFLOWS = [
  'ACCORD_REQUIS', 'AUCUNE_SEANCE_FACTURABLE', 'CODE_PEC_DEJA_UTILISE', 'CRENEAU_OCCUPE', 'DOCUMENT_NON_FACTURABLE', 'ENCAISSEMENT_ABANDONNE',
  'ENCAISSEMENT_NON_CORRIGEABLE', 'FACTURE_DEJA_ANNULEE', 'HORS_ACCORD_CONFIRMATION_REQUISE', 'LISTE_SEANCES_CHANGEE', 'PAIEMENT_DEJA_ANNULE', 'PEC_FACTUREE',
  'PEC_FIGEE', 'PEC_INCOMPLETE', 'PEC_NON_CONFIRMEE', 'PEC_REFUSEE', 'PEC_VERROUILLEE', 'RDV_DEJA_RATTACHE', 'SEANCE_ENCAISSEE', 'SEANCE_FACTUREE',
  'SEANCE_NON_EFFECTUEE', 'TARIF_PEC_MANQUANT', 'TRANSITION_INTERDITE', 'VERSION_CONFLICT',
];
const CODES_ACCES = ['ACCES_REFUSE', 'RESSOURCE_INTROUVABLE', 'NETWORK', 'ERREUR_GENERIQUE'];
const ROLES = ['KINE', 'SECRETAIRE', 'TOUS', 'PERSONNE'];

describe('catalogue de déblocage (U3a.1)', () => {
  it('couvre les 24 codes de l index de workflows-metier.md et 4 codes d accès / génériques', () => {
    expect(INDEX_WORKFLOWS).toHaveLength(24);
    for (const code of [...INDEX_WORKFLOWS, ...CODES_ACCES]) {
      expect(resoudreEntree(code, undefined), code).not.toBeNull();
    }
  });

  it('chaque entrée a les trois textes (quoi, comment, qui) non vides dans fr.json, et les mêmes clés en TODO_AR dans ar.json', () => {
    const fr = lire('fr');
    const ar = lire('ar');
    expect(Object.keys(CATALOGUE_DEBLOCAGE).length).toBeGreaterThanOrEqual(24 + 4);
    for (const cle of Object.keys(CATALOGUE_DEBLOCAGE)) {
      for (const partie of ['quoi', 'comment', 'qui'] as const) {
        const texte = chemin(fr, cleDeblocage(cle, partie));
        expect(typeof texte === 'string' && texte.trim().length > 0, `${cle}.${partie} (fr)`).toBe(true);
        const texteAr = chemin(ar, cleDeblocage(cle, partie));
        expect(typeof texteAr === 'string' && texteAr.startsWith('TODO_AR'), `${cle}.${partie} (ar)`).toBe(true);
      }
    }
  });

  it('le rôle qui peut est l un des quatre : Kiné, Secrétaire, Tous, Personne', () => {
    for (const [cle, entree] of Object.entries(CATALOGUE_DEBLOCAGE)) expect(ROLES, cle).toContain(entree.roleQuiPeut);
  });

  it('CODES_CATALOGUE liste tous les codes de base (sans raison)', () => {
    for (const code of [...INDEX_WORKFLOWS, ...CODES_ACCES]) expect(CODES_CATALOGUE, code).toContain(code);
  });
});

describe('choix du message par raison (U3a.4)', () => {
  it('ENCAISSEMENT_NON_CORRIGEABLE : trois messages distincts, le dernier dit de rouvrir depuis la séance', () => {
    const fr = lire('fr');
    const textes = ['PAIEMENT_ACTIF', 'FACTURE_ACTIVE', 'ENCAISSEMENT_ABANDONNE'].map((r) => {
      const t = resoudreEntree('ENCAISSEMENT_NON_CORRIGEABLE', r);
      expect(t?.cle).toBe(`ENCAISSEMENT_NON_CORRIGEABLE.${r}`);
      return chemin(fr, cleDeblocage(t!.cle, 'quoi')) as string;
    });
    expect(new Set(textes).size).toBe(3);
    expect(chemin(fr, cleDeblocage('ENCAISSEMENT_NON_CORRIGEABLE.ENCAISSEMENT_ABANDONNE', 'comment'))).toMatch(/Rouvrir l'encaissement depuis la séance/);
  });

  it('ACCORD_REQUIS : la raison EN_ATTENTE ou REFUSEE choisit le message (D-87)', () => {
    expect(resoudreEntree('ACCORD_REQUIS', 'EN_ATTENTE')?.cle).toBe('ACCORD_REQUIS.EN_ATTENTE');
    expect(resoudreEntree('ACCORD_REQUIS', 'REFUSEE')?.cle).toBe('ACCORD_REQUIS.REFUSEE');
    const fr = lire('fr');
    expect(chemin(fr, 'deblocage.ACCORD_REQUIS.EN_ATTENTE.quoi')).not.toEqual(chemin(fr, 'deblocage.ACCORD_REQUIS.REFUSEE.quoi'));
  });

  it('ACCORD_REQUIS sans raison (serveur ancien) : repli sur le message de base, jamais d absence', () => {
    expect(resoudreEntree('ACCORD_REQUIS', undefined)?.cle).toBe('ACCORD_REQUIS');
    expect(resoudreEntree('ACCORD_REQUIS', 'RAISON_FUTURE')?.cle).toBe('ACCORD_REQUIS');
  });

  it('DOCUMENT_NON_FACTURABLE distingue « reçu » de « rien à facturer, la CNAM prend tout » ; PAIEMENT_DEJA_ANNULE d une ligne d annulation n affirme rien', () => {
    const fr = lire('fr');
    expect(resoudreEntree('DOCUMENT_NON_FACTURABLE', 'RECU')?.cle).toBe('DOCUMENT_NON_FACTURABLE.RECU');
    expect(resoudreEntree('DOCUMENT_NON_FACTURABLE', 'RESTE_A_CHARGE_NUL')?.cle).toBe('DOCUMENT_NON_FACTURABLE.RESTE_A_CHARGE_NUL');
    expect(chemin(fr, 'deblocage.DOCUMENT_NON_FACTURABLE.RECU.quoi')).toMatch(/reçu/);
    expect(chemin(fr, 'deblocage.DOCUMENT_NON_FACTURABLE.RESTE_A_CHARGE_NUL.quoi')).toMatch(/rien à facturer au patient/i);
    expect(resoudreEntree('PAIEMENT_DEJA_ANNULE', 'LIGNE_ANNULATION')?.cle).toBe('PAIEMENT_DEJA_ANNULE.LIGNE_ANNULATION');
    expect(String(chemin(fr, 'deblocage.PAIEMENT_DEJA_ANNULE.LIGNE_ANNULATION.quoi'))).not.toMatch(/déjà annulé/);
  });

  it('VERSION_CONFLICT nomme l objet (PEC, rendez-vous, encaissement) ; TRANSITION_INTERDITE dit que l état a changé', () => {
    const fr = lire('fr');
    for (const objet of ['PEC', 'RENDEZ_VOUS', 'ENCAISSEMENT']) expect(resoudreEntree('VERSION_CONFLICT', objet)?.cle).toBe(`VERSION_CONFLICT.${objet}`);
    expect(chemin(fr, 'deblocage.VERSION_CONFLICT.PEC.quoi')).toMatch(/PEC/);
    expect(chemin(fr, 'deblocage.VERSION_CONFLICT.RENDEZ_VOUS.quoi')).toMatch(/rendez-vous/);
    expect(chemin(fr, 'deblocage.VERSION_CONFLICT.ENCAISSEMENT.quoi')).toMatch(/encaissement/);
    expect(chemin(fr, 'deblocage.TRANSITION_INTERDITE.quoi')).toMatch(/état .* a changé/);
  });
});

describe('PEC_VERROUILLEE : variante sans issue (U3a.6, trou 7)', () => {
  it('personne ne peut, texte exact de la story, aucun chemin inventé', () => {
    const fr = lire('fr');
    expect(CATALOGUE_DEBLOCAGE['PEC_VERROUILLEE'].roleQuiPeut).toBe('PERSONNE');
    expect(CATALOGUE_DEBLOCAGE['PEC_VERROUILLEE'].lien).toBeUndefined();
    expect(`${chemin(fr, 'deblocage.PEC_VERROUILLEE.quoi')} ${chemin(fr, 'deblocage.PEC_VERROUILLEE.comment')}`).toBe(
      "Cette PEC est déposée ou remboursée : elle ne peut plus être modifiée. Aucune correction n'est possible pour l'instant.",
    );
  });
});

describe('qui peut débloquer : conforme aux tableaux de gardes (trou 2, 11, colonne « Qui peut débloquer »)', () => {
  it.each([
    ['SEANCE_FACTUREE', 'KINE'],
    ['SEANCE_ENCAISSEE', 'KINE'],
    ['PEC_FACTUREE', 'KINE'],
    ['HORS_ACCORD_CONFIRMATION_REQUISE', 'KINE'],
    ['PEC_VERROUILLEE', 'PERSONNE'],
    ['VERSION_CONFLICT', 'TOUS'],
    ['TRANSITION_INTERDITE', 'TOUS'],
    ['CRENEAU_OCCUPE', 'TOUS'],
    ['RDV_DEJA_RATTACHE', 'TOUS'],
    ['SEANCE_NON_EFFECTUEE', 'TOUS'],
    ['ENCAISSEMENT_ABANDONNE', 'TOUS'],
    ['PEC_INCOMPLETE', 'KINE'],
    ['PEC_REFUSEE', 'KINE'],
    ['PEC_FIGEE', 'KINE'],
    ['CODE_PEC_DEJA_UTILISE', 'KINE'],
    ['PEC_NON_CONFIRMEE', 'KINE'],
    ['TARIF_PEC_MANQUANT', 'KINE'],
    ['LISTE_SEANCES_CHANGEE', 'KINE'],
    ['AUCUNE_SEANCE_FACTURABLE', 'TOUS'],
    ['FACTURE_DEJA_ANNULEE', 'TOUS'],
    ['ACCES_REFUSE', 'KINE'],
  ])('%s : %s', (code, role) => {
    expect(resoudreEntree(code, undefined)?.entree.roleQuiPeut).toBe(role);
  });
});
