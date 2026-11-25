import { NomIcone } from '../../shared/ui/icones';
import { Nuance } from './nuances';

/**
 * Statuts affichés d'une séance (réponse au trou 23 de workflows-metier.md) : UNE table, alimentée par les tableaux « Libellés proposés » 2.3 et 2.4.
 * Les états dérivés (« à encaisser », « payée », « hors accord », « accord en attente ») sont nommés ICI et nulle part ailleurs : un écran ne les recalcule pas.
 * Le code est stable (`data-code` lu par les e2e) ; le libellé vient de `fr.json` (`statut.seance.<code>`).
 */
export const CODES_STATUT_SEANCE = [
  'PLANIFIE', 'EFFECTUE', 'EFFECTUE_A_ENCAISSER', 'EFFECTUE_PARTIEL', 'EFFECTUE_PAYEE', 'EFFECTUE_HORS_ACCORD', 'EFFECTUE_SANS_ACCORD', 'ABSENT', 'ANNULE', 'INCONNU',
] as const;
export type CodeStatutSeance = (typeof CODES_STATUT_SEANCE)[number];

/** Action recommandée, de la colonne « Prochaine action recommandée » des tableaux. */
export type ActionSeance = 'MARQUER_FAITE' | 'ENCAISSER' | 'ENCAISSER_RESTE' | 'REMETTRE_FACTURE' | 'SAISIR_ACCORD' | 'REPLANIFIER' | 'AUCUNE';

export interface LigneStatutSeance {
  code: CodeStatutSeance;
  libelleCle: string;
  nuance: Nuance;
  /** Icône propre au statut ; absente = celle de la nuance. Le mot et l'icône sont toujours rendus ensemble. */
  icone?: NomIcone;
}

const ligne = (code: CodeStatutSeance, nuance: Nuance, icone?: NomIcone): LigneStatutSeance => ({ code, libelleCle: `statut.seance.${code}`, nuance, icone });

/** Tableau 2.3 (séance) et 2.4 (paiement). Aucune ligne n'est de nuance Erreur : « hors accord » est une information, pas un échec (D-C7). */
export const TABLE_STATUT_SEANCE: Readonly<Record<CodeStatutSeance, LigneStatutSeance>> = {
  PLANIFIE: ligne('PLANIFIE', 'neutre', 'horloge'),
  // Paiement INCONNU : l'agenda ne reçoit pas l'état de l'encaissement (voir dette D-120). On dit seulement ce qui est sûr : la séance est faite.
  EFFECTUE: ligne('EFFECTUE', 'succes'),
  EFFECTUE_A_ENCAISSER: ligne('EFFECTUE_A_ENCAISSER', 'attention', 'piece'),
  EFFECTUE_PARTIEL: ligne('EFFECTUE_PARTIEL', 'cours', 'piece'),
  EFFECTUE_PAYEE: ligne('EFFECTUE_PAYEE', 'succes'),
  EFFECTUE_HORS_ACCORD: ligne('EFFECTUE_HORS_ACCORD', 'attention'),
  EFFECTUE_SANS_ACCORD: ligne('EFFECTUE_SANS_ACCORD', 'cours'),
  ABSENT: ligne('ABSENT', 'neutre'),
  ANNULE: ligne('ANNULE', 'neutre'),
  INCONNU: ligne('INCONNU', 'neutre'),
};

/** État de paiement de la séance, quand l'écran le connaît (`undefined` = inconnu, cas de l'agenda). */
export type PaiementSeance = 'AUCUN' | 'PARTIEL' | 'SOLDE';

export interface EntreeStatutSeance {
  /** `PLANIFIE`, `EFFECTUE`, `ABSENT`, `ANNULE` ; toute autre valeur (futur serveur) donne « Statut inconnu ». */
  statut: string;
  horsAccord?: boolean;
  /** Accord de la PEC de la séance (`EN_ATTENTE`, `ACCORDEE`, ...) ; absent ou nul = séance sans PEC (patient hors CNAM). */
  accord?: string | null;
  paiement?: PaiementSeance | null;
}

export function statutSeance(e: EntreeStatutSeance): LigneStatutSeance {
  switch (e.statut) {
    case 'PLANIFIE':
      return TABLE_STATUT_SEANCE.PLANIFIE;
    case 'ABSENT':
      return TABLE_STATUT_SEANCE.ABSENT;
    case 'ANNULE':
      return TABLE_STATUT_SEANCE.ANNULE;
    case 'EFFECTUE':
      if (e.horsAccord) return TABLE_STATUT_SEANCE.EFFECTUE_HORS_ACCORD;
      if (e.accord === 'EN_ATTENTE') return TABLE_STATUT_SEANCE.EFFECTUE_SANS_ACCORD;
      if (e.paiement === 'PARTIEL') return TABLE_STATUT_SEANCE.EFFECTUE_PARTIEL;
      if (e.paiement === 'SOLDE') return TABLE_STATUT_SEANCE.EFFECTUE_PAYEE;
      if (e.paiement === 'AUCUN') return TABLE_STATUT_SEANCE.EFFECTUE_A_ENCAISSER;
      return TABLE_STATUT_SEANCE.EFFECTUE;
    default:
      return TABLE_STATUT_SEANCE.INCONNU;
  }
}

/** Colonne « Prochaine action recommandée » : la SEULE action principale d'une carte de séance (U2.2). */
export function actionPrincipaleSeance(e: EntreeStatutSeance): ActionSeance {
  const code = statutSeance(e).code;
  switch (code) {
    case 'PLANIFIE':
      return 'MARQUER_FAITE';
    case 'EFFECTUE':
    case 'EFFECTUE_A_ENCAISSER':
    case 'EFFECTUE_HORS_ACCORD':
      return 'ENCAISSER';
    case 'EFFECTUE_PARTIEL':
      return 'ENCAISSER_RESTE';
    case 'EFFECTUE_PAYEE':
      return e.accord ? 'AUCUNE' : 'REMETTRE_FACTURE';
    case 'EFFECTUE_SANS_ACCORD':
      return 'SAISIR_ACCORD';
    case 'ABSENT':
    case 'ANNULE':
      return 'REPLANIFIER';
    default:
      return 'AUCUNE';
  }
}
