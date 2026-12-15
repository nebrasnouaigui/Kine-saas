import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import { ICONES } from '../../shared/ui/icones';
import { ICONE_PAR_NUANCE, NUANCES } from './nuances';
import { CODES_STATUT_SEANCE, TABLE_STATUT_SEANCE, actionPrincipaleSeance, statutSeance } from './statut-seance';

const fr = JSON.parse(readFileSync(resolve(process.cwd(), 'public/i18n/fr.json'), 'utf8')) as Record<string, unknown>;
const texte = (cle: string): string => cle.split('.').reduce<unknown>((o, p) => (o as Record<string, unknown>)?.[p], fr) as string;

/** Une ligne de test par ligne des tableaux « Libellés proposés » de workflows-metier.md 2.3 et 2.4 (U2.2, U2.6, réponse au trou 23). */
describe('module de statuts de la séance, piloté par table (tableaux 2.3 et 2.4)', () => {
  it.each([
    // [description, entrée, code, libellé, nuance, action principale]
    ['PLANIFIE', { statut: 'PLANIFIE' }, 'PLANIFIE', 'Prévue', 'neutre', 'MARQUER_FAITE'],
    ['EFFECTUE sans encaissement', { statut: 'EFFECTUE', paiement: 'AUCUN' }, 'EFFECTUE_A_ENCAISSER', 'Faite, à encaisser', 'attention', 'ENCAISSER'],
    ['EFFECTUE paiement partiel', { statut: 'EFFECTUE', paiement: 'PARTIEL' }, 'EFFECTUE_PARTIEL', 'Faite, paiement partiel', 'cours', 'ENCAISSER_RESTE'],
    ['EFFECTUE payée, patient hors CNAM', { statut: 'EFFECTUE', paiement: 'SOLDE' }, 'EFFECTUE_PAYEE', 'Faite et payée', 'succes', 'REMETTRE_FACTURE'],
    ['EFFECTUE payée, patient avec PEC', { statut: 'EFFECTUE', paiement: 'SOLDE', accord: 'ACCORDEE' }, 'EFFECTUE_PAYEE', 'Faite et payée', 'succes', 'AUCUNE'],
    ['EFFECTUE hors accord', { statut: 'EFFECTUE', horsAccord: true, accord: 'ACCORDEE' }, 'EFFECTUE_HORS_ACCORD', 'Faite, hors accord CNAM', 'attention', 'ENCAISSER'],
    ['EFFECTUE sans accord (accord en attente)', { statut: 'EFFECTUE', accord: 'EN_ATTENTE' }, 'EFFECTUE_SANS_ACCORD', 'Faite, accord en attente', 'cours', 'SAISIR_ACCORD'],
    ['ABSENT', { statut: 'ABSENT' }, 'ABSENT', 'Patient absent', 'neutre', 'REPLANIFIER'],
    ['ANNULE', { statut: 'ANNULE' }, 'ANNULE', 'Annulée', 'neutre', 'REPLANIFIER'],
  ] as const)('%s', (_d, entree, code, libelle, nuance, action) => {
    const s = statutSeance(entree);
    expect(s.code).toBe(code);
    expect(texte(s.libelleCle)).toBe(libelle);
    expect(s.nuance).toBe(nuance);
    expect(actionPrincipaleSeance(entree)).toBe(action);
  });

  it('priorité : « hors accord » prime sur « sans accord » et sur le paiement ; « sans accord » prime sur le paiement', () => {
    expect(statutSeance({ statut: 'EFFECTUE', horsAccord: true, accord: 'EN_ATTENTE', paiement: 'SOLDE' }).code).toBe('EFFECTUE_HORS_ACCORD');
    expect(statutSeance({ statut: 'EFFECTUE', accord: 'EN_ATTENTE', paiement: 'SOLDE' }).code).toBe('EFFECTUE_SANS_ACCORD');
  });

  it('paiement inconnu (l’agenda ne le reçoit pas) : « Faite », jamais « à encaisser » inventé ; l’action reste « Encaisser » (la boîte montre l’état réel)', () => {
    const s = statutSeance({ statut: 'EFFECTUE' });
    expect(s.code).toBe('EFFECTUE');
    expect(texte(s.libelleCle)).toBe('Faite');
    expect(actionPrincipaleSeance({ statut: 'EFFECTUE' })).toBe('ENCAISSER');
  });

  it('statut inconnu (futur serveur) : libellé « Statut inconnu », aucune action principale', () => {
    const s = statutSeance({ statut: 'NOUVEAU_STATUT' });
    expect(s.code).toBe('INCONNU');
    expect(texte(s.libelleCle)).toBe('Statut inconnu');
    expect(actionPrincipaleSeance({ statut: 'NOUVEAU_STATUT' })).toBe('AUCUNE');
  });

  it('chaque ligne de la table a un libellé traduit non vide, une nuance parmi les 5 et une icône du registre', () => {
    for (const code of CODES_STATUT_SEANCE) {
      const l = TABLE_STATUT_SEANCE[code];
      expect(texte(l.libelleCle), code).toBeTruthy();
      expect(NUANCES, code).toContain(l.nuance);
      expect(Object.keys(ICONES), code).toContain(l.icone ?? ICONE_PAR_NUANCE[l.nuance]);
    }
  });

  it('aucun statut de séance n’est de nuance Erreur : « hors accord » et « 0 séance restante » sont des informations (D-C7)', () => {
    for (const code of CODES_STATUT_SEANCE) expect(TABLE_STATUT_SEANCE[code].nuance, code).not.toBe('erreur');
  });
});
