/** Contrat S-UI-4a (openapi 0.11.0, tag premiers-pas) : checklist DÉRIVÉE des données du cabinet ; seul le masquage est stocké. Aucune donnée de santé. */

/** Codes des étapes, dans l'ordre d'affichage fixé par le serveur. */
export const CODES_ETAPES = ['TARIF_DUREE', 'PREMIER_PATIENT', 'PREMIERE_PLANIFICATION', 'PREMIERE_PEC', 'PREMIER_ENCAISSEMENT'] as const;
export type CodeEtape = (typeof CODES_ETAPES)[number];

export interface EtapePremiersPas {
  code: CodeEtape;
  fait: boolean;
  /** Droit nécessaire pour faire l'étape. */
  droitRequis: string;
  /** Écran de l'étape ; `null` = le demandeur n'a pas le droit : jamais de lien, « Demandez au kiné... » si l'étape n'est pas faite. */
  lienFront: string | null;
}

export interface PremiersPas {
  etapes: EtapePremiersPas[];
  /** Propres au demandeur : une secrétaire n'a pas l'étape PEC (total 4). */
  faites: number;
  total: number;
  /** Masquage décidé par le serveur (préférence, ou fin déjà affichée une fois). */
  masquee: boolean;
}

export interface MasquagePremiersPas {
  masquee: boolean;
}
