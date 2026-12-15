// Types alignés à la main sur docs/architecture/openapi.yaml v0.6.0 (GET /referentiels/centres-cnam, ADR-026).

/** Un bureau (centre) CNAM du référentiel global. Source non officielle ; le code postal n'est ni affiché ni utilisé. */
export interface CentreCnam {
  /** 2 chiffres. */
  code: string;
  /** Nom tel qu'observé, jamais traduit. */
  nom: string;
  codePostal?: string | null;
  /** Faux : bureau désactivé, qui n'est plus proposé à la saisie mais garde son nom sur les PEC existantes. */
  actif: boolean;
}
