/**
 * Actions d'audit et type de ressource de la déclaration CNAM (S7a, contrat 0.12.0). Dans un fichier À PART (importé par le journal d'accès, écran paresseux, et par le mock) :
 * des chaînes ajoutées à `models.ts` entreraient dans le bundle initial, dont la marge est NULLE (D-153). Les types, eux, sont effacés.
 * TRANSITION_DECLARATION est du lot 2 (au contrat, pas encore émis par le serveur) : le journal le tolère déjà.
 */
export const AUDIT_ACTIONS_DECLARATION = ['CREATE_DECLARATION', 'LIST_DECLARATION', 'READ_DECLARATION', 'UPDATE_DECLARATION', 'TRANSITION_DECLARATION', 'LIST_A_DECLARER'] as const;
export const TYPES_RESSOURCE_DECLARATION = ['DECLARATION'] as const;
