import { NomIcone } from '../../shared/ui/icones';
import { Nuance } from './nuances';

/**
 * Statuts affichés d'une PEC, en mots simples : tableaux « Libellés proposés » 2.1 (accord de la CNAM) et 2.2 (cycle) de workflows-metier.md.
 * Les deux axes sont indépendants (ADR-018) : « Confirmée » est une validation interne, jamais un accord de la CNAM. Aucun écran ne les nomme ailleurs (U3b.10).
 * Le code est stable (`data-code` lu par les e2e) ; le libellé vient de `fr.json` (`statut.pec.accord.<code>`, `statut.pec.cycle.<code>`).
 */
export const CODES_ACCORD_PEC = ['EN_ATTENTE', 'ACCORDEE', 'REDUITE', 'REFUSEE', 'INCONNU'] as const;
export type CodeAccordPec = (typeof CODES_ACCORD_PEC)[number];
export const CODES_CYCLE_PEC = ['BROUILLON', 'CONFIRMEE', 'DEPOSEE', 'REMBOURSEE', 'INCONNU'] as const;
export type CodeCyclePec = (typeof CODES_CYCLE_PEC)[number];

export interface LigneStatutPec {
  code: string;
  libelleCle: string;
  nuance: Nuance;
  icone?: NomIcone;
  /** Paramètres d'interpolation du libellé et du détail (comptages). */
  parametres?: Record<string, unknown>;
  /** Phrase d'appoint (« X séances accordées »). */
  detailCle?: string;
}

export interface EntreeStatutAccord {
  statutAccord: string;
  /** Séances autorisées par la CNAM et prescrites : sert à « Accord réduit : X séances sur Y ». */
  autorisees?: number | null;
  prescrites?: number | null;
}

/** Tableau 2.1. « Réduit » est de nuance Attention (information, pas un échec) ; seul « Refusé » est Erreur. */
export function statutAccordPec(e: EntreeStatutAccord): LigneStatutPec {
  const n = e.autorisees ?? 0;
  switch (e.statutAccord) {
    case 'EN_ATTENTE':
      return { code: 'EN_ATTENTE', libelleCle: 'statut.pec.accord.EN_ATTENTE', nuance: 'cours', icone: 'horloge' };
    case 'ACCORDEE':
      return { code: 'ACCORDEE', libelleCle: 'statut.pec.accord.ACCORDEE', nuance: 'succes', parametres: { n }, detailCle: n >= 2 ? 'ui.comptage.seanceAccordee.plusieurs' : 'ui.comptage.seanceAccordee.une' };
    case 'REDUITE':
      return {
        code: 'REDUITE', libelleCle: n >= 2 ? 'statut.pec.accord.REDUITE.plusieurs' : 'statut.pec.accord.REDUITE.une', nuance: 'attention', parametres: { n, y: e.prescrites ?? 0 },
      };
    case 'REFUSEE':
      return { code: 'REFUSEE', libelleCle: 'statut.pec.accord.REFUSEE', nuance: 'erreur' };
    default:
      return { code: 'INCONNU', libelleCle: 'statut.pec.accord.INCONNU', nuance: 'neutre' };
  }
}

/** Tableau 2.2. */
export function statutCyclePec(cycle: string): LigneStatutPec {
  switch (cycle) {
    case 'BROUILLON':
      return { code: 'BROUILLON', libelleCle: 'statut.pec.cycle.BROUILLON', nuance: 'neutre', icone: 'horloge' };
    case 'CONFIRMEE':
      return { code: 'CONFIRMEE', libelleCle: 'statut.pec.cycle.CONFIRMEE', nuance: 'cours' };
    case 'DEPOSEE':
      return { code: 'DEPOSEE', libelleCle: 'statut.pec.cycle.DEPOSEE', nuance: 'cours' };
    case 'REMBOURSEE':
      return { code: 'REMBOURSEE', libelleCle: 'statut.pec.cycle.REMBOURSEE', nuance: 'succes' };
    default:
      return { code: 'INCONNU', libelleCle: 'statut.pec.cycle.INCONNU', nuance: 'neutre' };
  }
}
