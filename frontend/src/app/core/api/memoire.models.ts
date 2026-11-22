// Types alignés à la main sur docs/architecture/openapi.yaml v0.9.0 (tag facturation-pec, schéma MemoireSeances ; extrait normatif du plan S6b, section 5), ADR-011.
import type { PatientNom } from './encaissement.models';

/** Mémoire de séances d'une PEC : séances EFFECTUE rattachées, dans l'accord. Recalculé à chaque ouverture, sans valeur probante (accompagne un dépôt). */
export interface MemoireSeances {
  patient: PatientNom;
  pecCode: string;
  praticienNom: string;
  cabinetNom: string;
  /** Jour du cabinet (yyyy-MM-dd). */
  dateEdition: string;
  /** Dates locales du cabinet, ascendantes (yyyy-MM-dd) ; la n-ième est la séance n. */
  seances: string[];
  nbSeances: number;
  premiereSeance: string | null;
  derniereSeance: string | null;
  /** Fréquence prescrite (séances par semaine), indicative ; nulle si non renseignée. */
  frequenceParSemaine?: number | null;
  /** Séances hors accord NON incluses dans la liste (information d'écran, pas de ligne). */
  nbHorsAccordNonInclues: number;
}
