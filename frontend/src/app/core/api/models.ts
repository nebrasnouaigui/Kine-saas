// Types alignés à la main sur docs/architecture/openapi.yaml (partie S1), ADR-011.
import type { AUDIT_ACTIONS_DECLARATION, TYPES_RESSOURCE_DECLARATION } from './audit-declaration';
export type Role = 'KINE' | 'SECRETAIRE';

export const PERMISSIONS = [
  'UTILISATEUR_GERER', 'AUDIT_LIRE', 'PATIENT_LIRE', 'PATIENT_ECRIRE', 'CONSENTEMENT_ECRIRE', 'AGENDA_LIRE', 'AGENDA_ECRIRE', 'CABINET_PARAMETRER',
  'PRISE_EN_CHARGE_LIRE', 'PRISE_EN_CHARGE_ECRIRE', 'CLINIQUE_LIRE', 'CLINIQUE_ECRIRE', 'ENCAISSER', 'ENCAISSEMENT_ANNULER', 'BORDEREAU_GERER',
  'FACTURE_PEC_GERER', 'MEMOIRE_SEANCES_LIRE', 'DECLARATION_GERER',
] as const;
/** Une permission inconnue (futur serveur) doit être ignorée par le client (contrat v0.2). */
export type Permission = (typeof PERMISSIONS)[number];

export type EnvironnementApi = 'DEV' | 'DEMO' | 'PROD' | 'N/A';

/** GET /config (public) : pilote le bandeau DONNÉES FICTIVES. */
export interface ConfigPublique {
  environnement: EnvironnementApi;
  donneesFictives: boolean;
}

export interface LoginRequest {
  email: string;
  motDePasse: string;
}

export interface ChangerMotDePasse {
  ancien: string;
  nouveau: string;
}

export interface Moi {
  id: string;
  email: string;
  nom: string;
  prenom: string | null;
  role: Role;
  cabinetId: string;
  cabinetNom: string | null;
  permissions: Permission[];
  doitChangerMotDePasse: boolean;
}

export interface Utilisateur {
  id: string;
  email: string;
  nom: string;
  prenom: string | null;
  role: Role;
  actif: boolean;
  verrouilleJusqua: string | null;
  derniereConnexion: string | null;
}

export interface CreerUtilisateur {
  email: string;
  nom: string;
  prenom?: string;
  role?: 'SECRETAIRE';
  motDePasseTemporaire: string;
}

export interface ModifierUtilisateur {
  actif?: boolean;
  deverrouiller?: boolean;
}

export const AUDIT_ACTIONS = [
  'LOGIN', 'LOGIN_ECHEC', 'LOGOUT', 'COMPTE_VERROUILLE', 'CREATE_UTILISATEUR', 'UPDATE_UTILISATEUR',
  'READ_AUDIT', 'CREATE_PATIENT', 'READ_PATIENT', 'UPDATE_PATIENT', 'SEARCH_PATIENT',
  'CREATE_CONSENTEMENT', 'UPDATE_CONSENTEMENT', 'CREATE_SERIE', 'LIST_RDV', 'UPDATE_RDV',
  'CREATE_PEC', 'READ_PEC', 'LIST_PEC', 'UPDATE_PEC', 'CREATE_JOUR_FERIE', 'DELETE_JOUR_FERIE',
  'UPDATE_CABINET_PARAMETRES', 'CREATE_ENCAISSEMENT', 'READ_ENCAISSEMENT', 'CREATE_FACTURE', 'READ_FACTURE', 'CREATE_AVOIR',
  'LIST_IMPAYES', 'CREATE_PAIEMENT', 'CANCEL_PAIEMENT', 'READ_RECU', 'READ_CAISSE', 'UPDATE_ENCAISSEMENT',
  'READ_FACTURATION_PEC', 'READ_MEMOIRE_SEANCES',
] as const;
/** S7a : les actions et la ressource de la déclaration sont dans `audit-declaration.ts` (type seulement ici : le bundle initial est à marge nulle, D-153). */
export type AuditAction = (typeof AUDIT_ACTIONS)[number] | (typeof AUDIT_ACTIONS_DECLARATION)[number];

export const TYPES_RESSOURCE = ['UTILISATEUR', 'AUDIT', 'PATIENT', 'CONSENTEMENT', 'SERIE', 'RENDEZ_VOUS', 'PEC', 'JOUR_FERIE', 'CABINET', 'ENCAISSEMENT', 'FACTURE', 'PAIEMENT', 'RECU', 'CAISSE'] as const;
export type TypeRessource = (typeof TYPES_RESSOURCE)[number] | (typeof TYPES_RESSOURCE_DECLARATION)[number];

export interface AuditLog {
  id: string;
  occurredAt: string;
  utilisateurId: string | null;
  utilisateurNom: string | null;
  action: AuditAction;
  /** Type connu (TypeRessource) ou valeur future : le client tolère l'inconnu. */
  ressourceType: TypeRessource | (string & {}) | null;
  ressourceId: string | null;
  /** Libellé lisible calculé à la lecture (nom du patient ou de l'utilisateur ciblé) ; null si absent. */
  ressourceLibelle: string | null;
  patientId: string | null;
  ip: string | null;
}

export interface PageAuditLog {
  content: AuditLog[];
  page: number;
  size: number;
  totalElements: number;
}

export interface AuditFiltres {
  from?: string;
  to?: string;
  utilisateurId?: string;
  /** Contrat v0.3 : lignes qui concernent ce patient du cabinet (« qui a ouvert ce dossier »). */
  patientId?: string;
  action?: AuditAction;
  page: number;
  size: number;
}

/** Catalogue CodeErreur du contrat v0.2 (documentation ; un code inconnu est toléré). */
export const CODES_ERREUR = [
  'NON_AUTHENTIFIE', 'IDENTIFIANTS_INVALIDES', 'ACCES_REFUSE', 'CSRF_INVALIDE', 'MOT_DE_PASSE_A_CHANGER',
  'VALIDATION_ERROR', 'RESSOURCE_INTROUVABLE', 'METHODE_NON_SUPPORTEE', 'TYPE_NON_SUPPORTE', 'ERREUR_INTERNE',
  'EMAIL_DEJA_UTILISE', 'VERSION_CONFLICT', 'DOUBLON_PATIENT', 'CONSENTEMENT_DEJA_ACTIF', 'CRENEAU_OCCUPE',
  'CODE_PEC_DEJA_UTILISE', 'PEC_INCOMPLETE', 'PEC_REFUSEE', 'PEC_FIGEE', 'PEC_VERROUILLEE', 'TRANSITION_INTERDITE',
  'HORS_ACCORD_CONFIRMATION_REQUISE', 'RDV_DEJA_RATTACHE',
  'SEANCE_NON_EFFECTUEE', 'SEANCE_ENCAISSEE', 'SEANCE_FACTUREE', 'ENCAISSEMENT_ABANDONNE', 'PAIEMENT_DEJA_ANNULE', 'DOCUMENT_NON_FACTURABLE',
  'FACTURE_DEJA_ANNULEE', 'ENCAISSEMENT_NON_CORRIGEABLE',
  'PEC_NON_CONFIRMEE', 'ACCORD_REQUIS', 'AUCUNE_SEANCE_FACTURABLE', 'LISTE_SEANCES_CHANGEE', 'PEC_FACTUREE', 'TARIF_PEC_MANQUANT',
] as const;
export type CodeErreur = (typeof CODES_ERREUR)[number];

/** Catalogue CodeErreurChamp du contrat v0.2. */
export const CODES_ERREUR_CHAMP = [
  'REQUIRED', 'INVALID_LENGTH', 'INVALID_FORMAT', 'OUT_OF_RANGE', 'INVALID',
  'TROP_COURT', 'EGAL_EMAIL', 'MOT_DE_PASSE_INCORRECT', 'IDENTIQUE_ANCIEN', 'AUTO_DESACTIVATION_INTERDITE',
  'DATE_FUTURE', 'PRATICIEN_INVALIDE', 'TROP_DE_JOURS_FERIES',
] as const;
export type CodeErreurChamp = (typeof CODES_ERREUR_CHAMP)[number];

export interface ProblemeErreurChamp {
  field: string;
  code: string;
  params?: Record<string, unknown>;
}

/** application/problem+json (ADR-008). */
export interface Probleme {
  type?: string;
  title?: string;
  status: number;
  code: string;
  /** Extension de certains 409 (ENCAISSEMENT_NON_CORRIGEABLE, ACCORD_REQUIS) : choisit la variante du message de déblocage. */
  raison?: string;
  /** Extensions des 409 de la déclaration (S7a) : la déclaration en cause, son code, les deux bureaux, l'état. */
  declarationId?: string;
  codeAffiche?: string;
  bureauDeclaration?: string;
  bureauFacture?: string;
  statut?: string;
  /** 409 DECLARATION_INCOMPLETE (confirmation ou dépôt) : les factures qui ne sont plus conformes et pourquoi (S7a lot 2). */
  factures?: { factureId: string; raison: string }[];
  errors?: ProblemeErreurChamp[];
}
