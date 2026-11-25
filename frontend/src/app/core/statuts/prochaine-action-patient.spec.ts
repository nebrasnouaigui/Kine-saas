import { describe, expect, it } from 'vitest';
import { EntreeProchaineActionPatient, prochaineActionPatient } from './prochaine-action-patient';

const base: EntreeProchaineActionPatient = { consentementRecueilli: true, patientCnam: true, nbPec: 0, aSeriePlanifiee: false };

/** Table de décision U2.8 : quatre lignes, plus la variante secrétaire (« À faire par le kiné : créer la prise en charge »). */
describe('prochaine action d’une fiche patient, par table de décision (U2.8)', () => {
  it('ligne 1 : consentement non recueilli : « Recueillir le consentement »', () => {
    expect(prochaineActionPatient({ ...base, consentementRecueilli: false })).toBe('RECUEILLIR_CONSENTEMENT');
  });

  it('ligne 1 prime sur toutes les autres, même avec un patient CNAM sans PEC', () => {
    expect(prochaineActionPatient({ ...base, consentementRecueilli: false, nbPec: 0, patientCnam: true })).toBe('RECUEILLIR_CONSENTEMENT');
  });

  it('ligne 2 : consentement recueilli, aucune PEC et patient CNAM déclaré : « Créer la prise en charge »', () => {
    expect(prochaineActionPatient({ ...base, nbPec: 0, patientCnam: true })).toBe('CREER_PEC');
  });

  it('ligne 3 : sinon, aucune série planifiée : « Planifier une série » (patient hors CNAM : pas de PEC à créer)', () => {
    expect(prochaineActionPatient({ ...base, nbPec: 0, patientCnam: false, aSeriePlanifiee: false })).toBe('PLANIFIER_SERIE');
    expect(prochaineActionPatient({ ...base, nbPec: 2, patientCnam: true, aSeriePlanifiee: false })).toBe('PLANIFIER_SERIE');
  });

  it('ligne 4 : sinon : « Ouvrir l’agenda »', () => {
    expect(prochaineActionPatient({ ...base, nbPec: 1, aSeriePlanifiee: true })).toBe('OUVRIR_AGENDA');
    expect(prochaineActionPatient({ ...base, nbPec: 0, patientCnam: false, aSeriePlanifiee: true })).toBe('OUVRIR_AGENDA');
  });

  it('une PEC pas encore connue (liste non chargée) ne fait pas proposer « Créer la prise en charge » à tort', () => {
    expect(prochaineActionPatient({ ...base, nbPec: null })).toBe('PLANIFIER_SERIE');
  });

  it('une série planifiée inconnue (patient sans PEC) fait proposer « Planifier une série », la plus utile', () => {
    expect(prochaineActionPatient({ ...base, patientCnam: false, aSeriePlanifiee: null })).toBe('PLANIFIER_SERIE');
  });
});
