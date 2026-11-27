import { describe, expect, it } from 'vitest';
import { EntreeEtapesPec, etapesPec } from './etapes-pec';

const base: EntreeEtapesPec = { cycle: 'BROUILLON', accord: 'EN_ATTENTE', faites: 0, autorisees: 0, prescrites: 10, facture: 'AUCUNE' };
const etats = (e: Partial<EntreeEtapesPec>) => etapesPec({ ...base, ...e }).etapes.map((x) => `${x.code}:${x.etat}`);

/** U3b.1, T1 : table de décision du stepper de la PEC. L'étape courante est la première non terminée ; une étape qui attend un tiers n'a pas de bouton principal. */
describe('etapes-pec : table de décision (U3b.1)', () => {
  it('toujours 4 étapes dans cet ordre : Dossier, Accord CNAM, Séances faites, Facture CNAM', () => {
    expect(etats({})).toHaveLength(4);
    expect(etapesPec(base).etapes.map((e) => e.code)).toEqual(['DOSSIER', 'ACCORD', 'SEANCES', 'FACTURE']);
    expect(etapesPec(base).etapes.map((e) => e.libelleCle)).toEqual(['pec.etapes.DOSSIER', 'pec.etapes.ACCORD', 'pec.etapes.SEANCES', 'pec.etapes.FACTURE']);
  });

  it('brouillon (complet), accord en attente, kiné : Dossier en cours, Accord en attente, principal « Confirmer »', () => {
    const v = etapesPec(base);
    expect(etats({})).toEqual(['DOSSIER:en_cours', 'ACCORD:attente', 'SEANCES:a_venir', 'FACTURE:a_venir']);
    expect(v.action).toBe('CONFIRMER');
    expect(v.texteAttenteCle).toBe('pec.etapes.texteAttente');
  });

  it('confirmée, accord en attente : rien à faire (étape en attente avec un texte, SANS bouton principal)', () => {
    const v = etapesPec({ ...base, cycle: 'CONFIRMEE' });
    expect(etats({ cycle: 'CONFIRMEE' })).toEqual(['DOSSIER:fait', 'ACCORD:attente', 'SEANCES:a_venir', 'FACTURE:a_venir']);
    expect(v.action).toBe('AUCUNE');
    expect(v.texteAttenteCle).toBe('pec.etapes.texteAttente');
    expect(v.etapes[1].detailCle).toBe('pec.etapes.accordAttendu');
  });

  it('confirmée, accord reçu, 10 séances faites sur 10, sans facture : Facture en cours, principal « Voir l’aperçu et générer la facture »', () => {
    const v = etapesPec({ ...base, cycle: 'CONFIRMEE', accord: 'ACCORDEE', autorisees: 10, faites: 10 });
    expect(v.etapes.map((x) => `${x.code}:${x.etat}`)).toEqual(['DOSSIER:fait', 'ACCORD:fait', 'SEANCES:fait', 'FACTURE:en_cours']);
    expect(v.action).toBe('APERCU_FACTURE');
    expect(v.texteAttenteCle).toBeNull();
  });

  it('séances faites : « 3 sur 10 », étape Séances en cours, pas encore de bouton de facture', () => {
    const v = etapesPec({ ...base, cycle: 'CONFIRMEE', accord: 'ACCORDEE', autorisees: 10, faites: 3 });
    expect(v.etapes.map((x) => `${x.code}:${x.etat}`)).toEqual(['DOSSIER:fait', 'ACCORD:fait', 'SEANCES:en_cours', 'FACTURE:a_venir']);
    expect(v.etapes[2].parametres).toEqual({ faites: 3, total: 10 });
    expect(v.action).toBe('AUCUNE');
  });

  it('accord réduit : le total est le nombre AUTORISÉ, pas le prescrit (6 faites sur 6 = Séances faites)', () => {
    const v = etapesPec({ ...base, cycle: 'CONFIRMEE', accord: 'REDUITE', autorisees: 6, prescrites: 10, faites: 6 });
    expect(v.etapes[2]).toMatchObject({ etat: 'fait', parametres: { faites: 6, total: 6 } });
    expect(v.action).toBe('APERCU_FACTURE');
  });

  it('facture active : les 4 étapes sont faites, principal « Imprimer la facture » (jamais un second aperçu)', () => {
    const v = etapesPec({ ...base, cycle: 'CONFIRMEE', accord: 'ACCORDEE', autorisees: 10, faites: 10, facture: 'ACTIVE', numeroFacture: 'E-0001/2026' });
    expect(v.etapes.map((x) => x.etat)).toEqual(['fait', 'fait', 'fait', 'fait']);
    expect(v.action).toBe('IMPRIMER_FACTURE');
    expect(v.etapes[3].parametres).toMatchObject({ numero: 'E-0001/2026' });
  });

  it('facture active mais séances faites en cours (facture partielle) : les 4 étapes restent faites (la facture existe)', () => {
    const v = etapesPec({ ...base, cycle: 'CONFIRMEE', accord: 'ACCORDEE', autorisees: 10, faites: 6, facture: 'ACTIVE' });
    expect(v.etapes.map((x) => x.etat)).toEqual(['fait', 'fait', 'fait', 'fait']);
  });

  it('accord refusé : Accord en erreur (bloque), principal « Corriger l’accord si le refus est une erreur », en brouillon comme en confirmée', () => {
    for (const cycle of ['BROUILLON', 'CONFIRMEE']) {
      const v = etapesPec({ ...base, cycle, accord: 'REFUSEE' });
      expect(v.etapes[1].etat, cycle).toBe('bloque');
      expect(v.etapes[2].etat, cycle).toBe('a_venir');
      expect(v.action, cycle).toBe('CORRIGER_ACCORD');
    }
  });

  it('cycle Déposée : le dossier est fait ; le principal reste l’impression de la facture si elle existe', () => {
    const v = etapesPec({ ...base, cycle: 'DEPOSEE', accord: 'ACCORDEE', autorisees: 10, faites: 10, facture: 'ACTIVE' });
    expect(v.etapes.map((x) => x.etat)).toEqual(['fait', 'fait', 'fait', 'fait']);
    expect(v.action).toBe('IMPRIMER_FACTURE');
  });

  it('facture inconnue (secrétaire : le panneau de facturation est réservé au kiné) : l’étape Facture est « à venir » avec un texte honnête, jamais de principal de facturation', () => {
    const v = etapesPec({ ...base, cycle: 'CONFIRMEE', accord: 'ACCORDEE', autorisees: 10, faites: 10, facture: 'INCONNUE' });
    expect(v.etapes[3]).toMatchObject({ code: 'FACTURE', etat: 'a_venir', detailCle: 'pec.etapes.factureReservee' });
    expect(v.action).toBe('AUCUNE');
  });

  it('facture inconnue en brouillon : le principal reste « Confirmer » (la secrétaire lira « À faire par le kiné »)', () => {
    expect(etapesPec({ ...base, facture: 'INCONNUE' }).action).toBe('CONFIRMER');
  });

  it('une étape attend un tiers : jamais de bouton principal quand SEULE l’attente subsiste', () => {
    const v = etapesPec({ ...base, cycle: 'CONFIRMEE', accord: 'EN_ATTENTE', faites: 4 });
    expect(v.action).toBe('AUCUNE');
    expect(v.etapes.filter((e) => e.etat === 'attente')).toHaveLength(1);
  });

  it('statuts inconnus (futur serveur) : aucune erreur, accord « à venir »', () => {
    const v = etapesPec({ ...base, cycle: 'QUELQUE_CHOSE', accord: 'ZZZ' });
    expect(v.etapes[1].etat).toBe('a_venir');
  });
});
