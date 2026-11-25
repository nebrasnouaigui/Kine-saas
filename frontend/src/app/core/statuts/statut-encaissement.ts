import { NomIcone } from '../../shared/ui/icones';
import { Nuance } from './nuances';

/**
 * Statuts affichés d'un encaissement (tableau « Libellés proposés » de workflows-metier.md 2.4, trou 23) : calculés à la lecture à partir des montants
 * déjà chargés (`SoldeCalcul` côté serveur), jamais stockés. Le front n'invente aucun état : il nomme ceux du tableau.
 */
export const CODES_STATUT_ENCAISSEMENT = [
  'A_ENCAISSER', 'RIEN_PAYE', 'PARTIEL', 'PAYE', 'ABANDONNE', 'PAIEMENT_ANNULE', 'RIEN_A_PAYER', 'A_REGULARISER',
] as const;
export type CodeStatutEncaissement = (typeof CODES_STATUT_ENCAISSEMENT)[number];

export type ActionEncaissement = 'OUVRIR' | 'ENREGISTRER_PAIEMENT' | 'ENCAISSER_RESTE' | 'REMETTRE_FACTURE' | 'IMPRIMER_RECU' | 'ROUVRIR' | 'CORRIGER' | 'AUCUNE';

export interface LigneStatutEncaissement {
  code: CodeStatutEncaissement;
  libelleCle: string;
  nuance: Nuance;
  icone?: NomIcone;
  action: ActionEncaissement;
}

const ligne = (code: CodeStatutEncaissement, nuance: Nuance, action: ActionEncaissement, icone?: NomIcone): LigneStatutEncaissement => ({
  code, libelleCle: `statut.encaissement.${code}`, nuance, action, icone,
});

export const TABLE_STATUT_ENCAISSEMENT: Readonly<Record<CodeStatutEncaissement, LigneStatutEncaissement>> = {
  A_ENCAISSER: ligne('A_ENCAISSER', 'attention', 'OUVRIR', 'piece'),
  RIEN_PAYE: ligne('RIEN_PAYE', 'attention', 'ENREGISTRER_PAIEMENT', 'piece'),
  PARTIEL: ligne('PARTIEL', 'cours', 'ENCAISSER_RESTE', 'piece'),
  PAYE: ligne('PAYE', 'succes', 'IMPRIMER_RECU'),
  ABANDONNE: ligne('ABANDONNE', 'neutre', 'ROUVRIR'),
  PAIEMENT_ANNULE: ligne('PAIEMENT_ANNULE', 'erreur', 'ENREGISTRER_PAIEMENT'),
  RIEN_A_PAYER: ligne('RIEN_A_PAYER', 'neutre', 'AUCUNE'),
  A_REGULARISER: ligne('A_REGULARISER', 'attention', 'CORRIGER'),
};

/** Les montants et marques que l'écran possède déjà. `ouvert: false` = séance faite sans créance (« À encaisser »). */
export interface EntreeStatutEncaissement {
  ouvert?: boolean;
  statut?: string;
  resteAChargeMillimes?: number;
  soldeMillimes?: number;
  totalPayeMillimes?: number;
  typeDocument?: 'FACTURE' | 'RECU' | string;
  /** Le paiement le plus récent vient d'être annulé et rien n'est payé : « Paiement annulé ». */
  dernierPaiementAnnule?: boolean;
}

export function statutEncaissement(e: EntreeStatutEncaissement): LigneStatutEncaissement {
  if (e.ouvert === false) return TABLE_STATUT_ENCAISSEMENT.A_ENCAISSER;
  if (e.statut === 'ABANDONNEE') return TABLE_STATUT_ENCAISSEMENT.ABANDONNE;
  if ((e.resteAChargeMillimes ?? 0) <= 0) return TABLE_STATUT_ENCAISSEMENT.RIEN_A_PAYER; // trou 15 : la CNAM prend toute la séance
  const solde = e.soldeMillimes ?? e.resteAChargeMillimes ?? 0;
  if (solde <= 0) {
    const l = TABLE_STATUT_ENCAISSEMENT.PAYE;
    return { ...l, action: e.typeDocument === 'RECU' ? 'IMPRIMER_RECU' : 'REMETTRE_FACTURE' };
  }
  if ((e.totalPayeMillimes ?? 0) > 0) return TABLE_STATUT_ENCAISSEMENT.PARTIEL;
  return e.dernierPaiementAnnule ? TABLE_STATUT_ENCAISSEMENT.PAIEMENT_ANNULE : TABLE_STATUT_ENCAISSEMENT.RIEN_PAYE;
}
