/**
 * Prochaine action d'une fiche patient (U2.8), table de décision à quatre lignes, lue dans l'ordre :
 * 1. consentement non recueilli : « Recueillir le consentement » ;
 * 2. sinon, aucune PEC et patient CNAM déclaré : « Créer la prise en charge » ;
 * 3. sinon, aucune série planifiée : « Planifier une série » ;
 * 4. sinon : « Ouvrir l'agenda ».
 * Le droit de l'utilisateur ne change pas la décision : l'écran remplace le bouton par « À faire par le kiné : ... » quand le droit manque.
 */
export type ProchaineActionPatient = 'RECUEILLIR_CONSENTEMENT' | 'CREER_PEC' | 'PLANIFIER_SERIE' | 'OUVRIR_AGENDA';

export interface EntreeProchaineActionPatient {
  consentementRecueilli: boolean;
  /** Patient dont l'assurance CNAM est déclarée (numéro d'affiliation ou type d'assuré renseigné). */
  patientCnam: boolean;
  /** Nombre de PEC du patient ; `null` tant que la liste n'est pas chargée (rien n'est supposé). */
  nbPec: number | null;
  /** Une série de séances est planifiée ; `null` quand l'écran ne peut pas le savoir (patient sans PEC) : on propose alors de planifier. */
  aSeriePlanifiee: boolean | null;
}

export function prochaineActionPatient(e: EntreeProchaineActionPatient): ProchaineActionPatient {
  if (!e.consentementRecueilli) return 'RECUEILLIR_CONSENTEMENT';
  if (e.patientCnam && e.nbPec === 0) return 'CREER_PEC';
  if (e.aSeriePlanifiee !== true) return 'PLANIFIER_SERIE';
  return 'OUVRIR_AGENDA';
}
