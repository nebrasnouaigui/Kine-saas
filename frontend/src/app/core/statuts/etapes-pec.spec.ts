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

/**
 * S7a (D14, plan 12.2) : étape « Déclaration » pour le kiné SEUL (entrée `declaration` présente). Le composant `Etapes` n'est pas touché : le stepper s'allonge par les données.
 * Le bouton « Ajouter à une déclaration » n'est principal QUE pour une facture RÉELLE active hors déclaration ; une facture d'essai ne le propose jamais.
 */
describe('etapes-pec : étape « Déclaration » (S7a, kiné seul)', () => {
  const facturee: EntreeEtapesPec = { ...base, cycle: 'CONFIRMEE', accord: 'ACCORDEE', autorisees: 10, faites: 10, facture: 'ACTIVE', numeroFacture: '0001/2026' };
  const kine = (declaration: NonNullable<EntreeEtapesPec['declaration']>, o: Partial<EntreeEtapesPec> = {}) => etapesPec({ ...facturee, ...o, declaration });
  const derniere = (v: ReturnType<typeof etapesPec>) => v.etapes[v.etapes.length - 1];

  it('sans l’entrée `declaration` (secrétaire) : 4 étapes, le bouton reste « Imprimer la facture » (stepper de la secrétaire INCHANGÉ)', () => {
    const v = etapesPec(facturee);
    expect(v.etapes.map((e) => e.code)).toEqual(['DOSSIER', 'ACCORD', 'SEANCES', 'FACTURE']);
    expect(v.action).toBe('IMPRIMER_FACTURE');
  });

  it('avec l’entrée (kiné) : 5 étapes, la cinquième est « Déclaration »', () => {
    const v = kine({ essai: false, declaree: null });
    expect(v.etapes.map((e) => e.code)).toEqual(['DOSSIER', 'ACCORD', 'SEANCES', 'FACTURE', 'DECLARATION']);
    expect(derniere(v).libelleCle).toBe('pec.etapes.DECLARATION');
  });

  it('facture RÉELLE active hors déclaration : étape en cours « À ajouter à une déclaration », bouton principal « Ajouter à une déclaration »', () => {
    const v = kine({ essai: false, declaree: null });
    expect(derniere(v)).toMatchObject({ etat: 'en_cours', detailCle: 'pec.etapes.declarationAAjouter' });
    expect(v.action).toBe('DECLARER');
  });

  it('facture d’ESSAI active : étape « à venir » « Une facture d’essai ne se déclare pas », JAMAIS le bouton « Ajouter » : « Imprimer la facture » reste principal', () => {
    const v = kine({ essai: true, declaree: null });
    expect(derniere(v)).toMatchObject({ etat: 'a_venir', detailCle: 'pec.etapes.declarationEssai' });
    expect(v.action).toBe('IMPRIMER_FACTURE');
  });

  it('facture dans un BROUILLON : en cours « Dans la déclaration en préparation », pas de second bouton « Ajouter » (déjà dedans)', () => {
    const v = kine({ essai: false, declaree: { statut: 'BROUILLON' } });
    expect(derniere(v)).toMatchObject({ etat: 'en_cours', detailCle: 'pec.etapes.declarationBrouillon' });
    expect(v.action).toBe('IMPRIMER_FACTURE');
  });

  it('déclaration CONFIRMEE : en cours « Déclaration prête, pas encore déposée »', () => {
    const v = kine({ essai: false, declaree: { statut: 'CONFIRMEE', codeAffiche: 'DEC/11/2026/001' } });
    expect(derniere(v)).toMatchObject({ etat: 'en_cours', detailCle: 'pec.etapes.declarationConfirmee' });
    expect(v.action).toBe('IMPRIMER_FACTURE');
  });

  it.each(['DEPOSEE', 'TERMINEE'])('déclaration %s : étape faite, « Déposée le jj/mm/aaaa » grâce à dateDepot (jamais « acceptée »)', (statut) => {
    const v = kine({ essai: false, declaree: { statut, codeAffiche: 'DEC/11/2026/001', dateDepot: '2026-11-27' } }, { cycle: 'DEPOSEE' });
    expect(derniere(v)).toMatchObject({ etat: 'fait', detailCle: 'pec.etapes.declarationDeposeeLe', parametres: { date: '27/11/2026', code: 'DEC/11/2026/001' } });
    expect(v.action).toBe('IMPRIMER_FACTURE');
  });

  it('déclaration déposée sans date (serveur ancien) : étape faite, texte sans date, jamais une date inventée', () => {
    const v = kine({ essai: false, declaree: { statut: 'DEPOSEE', codeAffiche: 'DEC/11/2026/001', dateDepot: null } }, { cycle: 'DEPOSEE' });
    expect(derniere(v)).toMatchObject({ etat: 'fait', detailCle: 'pec.etapes.declarationDeposeeSansDate' });
  });

  it('statut de déclaration inconnu (futur serveur) : étape « à venir » sans texte inventé, jamais « Ajouter »', () => {
    const v = kine({ essai: false, declaree: { statut: 'ARCHIVEE' } });
    expect(derniere(v)).toMatchObject({ etat: 'a_venir' });
    expect(derniere(v).detailCle).toBeUndefined();
    expect(v.action).toBe('IMPRIMER_FACTURE');
  });

  it.each<Partial<EntreeEtapesPec>>([{ facture: 'AUCUNE' }, { facture: 'INCONNUE' }])('facture non active (%j) : l’étape Déclaration est « à venir », le bouton principal ne change pas', (o) => {
    const v = kine({ essai: false, declaree: null }, o);
    expect(derniere(v)).toMatchObject({ code: 'DECLARATION', etat: 'a_venir' });
    expect(v.action).not.toBe('DECLARER');
  });

  it('accord refusé : le principal reste « Corriger l’accord » (la déclaration n’éclipse jamais un blocage)', () => {
    const v = kine({ essai: false, declaree: null }, { accord: 'REFUSEE', facture: 'AUCUNE' });
    expect(v.action).toBe('CORRIGER_ACCORD');
  });

  it('un seul bouton principal : ni facture active, ni essai, ni déclaration ne produit deux actions (l’action est un seul code)', () => {
    for (const essai of [true, false]) for (const declaree of [null, { statut: 'BROUILLON' }, { statut: 'DEPOSEE' }]) {
      expect(typeof kine({ essai, declaree }).action).toBe('string');
    }
  });
});
