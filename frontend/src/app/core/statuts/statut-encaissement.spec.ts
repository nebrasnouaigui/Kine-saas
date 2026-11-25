import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import { CODES_STATUT_ENCAISSEMENT, TABLE_STATUT_ENCAISSEMENT, statutEncaissement } from './statut-encaissement';

const fr = JSON.parse(readFileSync(resolve(process.cwd(), 'public/i18n/fr.json'), 'utf8')) as Record<string, unknown>;
const texte = (cle: string): string => cle.split('.').reduce<unknown>((o, p) => (o as Record<string, unknown>)?.[p], fr) as string;

/** Une ligne de test par ligne du tableau « Libellés proposés » de workflows-metier.md 2.4 (états affichés d'un encaissement). */
describe('module de statuts de l’encaissement, piloté par table (tableau 2.4)', () => {
  it.each([
    ['À encaisser (séance faite, pas de créance)', { ouvert: false }, 'A_ENCAISSER', 'À encaisser', 'attention', 'OUVRIR'],
    ['Ouvert, rien payé', { statut: 'OUVERTE', resteAChargeMillimes: 15000, soldeMillimes: 15000, totalPayeMillimes: 0 }, 'RIEN_PAYE', 'Rien payé : {{montant}}', 'attention', 'ENREGISTRER_PAIEMENT'],
    ['Partiel', { statut: 'OUVERTE', resteAChargeMillimes: 15000, soldeMillimes: 5000, totalPayeMillimes: 10000 }, 'PARTIEL', 'Payé en partie : reste {{montant}}', 'cours', 'ENCAISSER_RESTE'],
    ['Soldé, document facture', { statut: 'OUVERTE', resteAChargeMillimes: 15000, soldeMillimes: 0, totalPayeMillimes: 15000, typeDocument: 'FACTURE' }, 'PAYE', 'Payé', 'succes', 'REMETTRE_FACTURE'],
    ['Soldé, document reçu', { statut: 'OUVERTE', resteAChargeMillimes: 15000, soldeMillimes: 0, totalPayeMillimes: 15000, typeDocument: 'RECU' }, 'PAYE', 'Payé', 'succes', 'IMPRIMER_RECU'],
    ['Abandonné', { statut: 'ABANDONNEE', resteAChargeMillimes: 15000, soldeMillimes: 15000, totalPayeMillimes: 0 }, 'ABANDONNE', 'Encaissement abandonné', 'neutre', 'ROUVRIR'],
    ['Paiement annulé', { statut: 'OUVERTE', resteAChargeMillimes: 15000, soldeMillimes: 15000, totalPayeMillimes: 0, dernierPaiementAnnule: true }, 'PAIEMENT_ANNULE', 'Paiement annulé', 'erreur', 'ENREGISTRER_PAIEMENT'],
    ['Reste à charge 0 (la CNAM prend tout)', { statut: 'OUVERTE', resteAChargeMillimes: 0, soldeMillimes: 0, totalPayeMillimes: 0 }, 'RIEN_A_PAYER', 'Rien à payer par le patient', 'neutre', 'AUCUNE'],
  ] as const)('%s', (_d, entree, code, libelle, nuance, action) => {
    const s = statutEncaissement(entree);
    expect(s.code).toBe(code);
    expect(texte(s.libelleCle)).toBe(libelle);
    expect(s.nuance).toBe(nuance);
    expect(s.action).toBe(action);
  });

  it('l’avertissement « Part CNAM à régulariser » est une ligne à part (nuance Attention, action : demander au kiné de corriger)', () => {
    const l = TABLE_STATUT_ENCAISSEMENT['A_REGULARISER'];
    expect(texte(l.libelleCle)).toBe('Part CNAM à régulariser');
    expect(l.nuance).toBe('attention');
    expect(l.action).toBe('CORRIGER');
  });

  it('chaque ligne a un libellé traduit non vide', () => {
    for (const code of CODES_STATUT_ENCAISSEMENT) expect(texte(TABLE_STATUT_ENCAISSEMENT[code].libelleCle), code).toBeTruthy();
  });
});
