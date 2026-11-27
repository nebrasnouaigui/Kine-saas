import { EtapeUi } from '../../shared/ui/etapes.component';

/**
 * Stepper de la PEC (U3b.1) : « Dossier », « Accord CNAM », « Séances faites », « Facture CNAM ». UNE table de décision, aucune règle métier ajoutée :
 * le front nomme les états que le serveur a déjà décidés (cycle, accord, compteurs, facture active).
 * Une étape qui attend un tiers (la réponse de la CNAM) est « en attente » avec un texte et ne porte JAMAIS le bouton principal.
 */
export type CodeEtapePec = 'DOSSIER' | 'ACCORD' | 'SEANCES' | 'FACTURE';

/** Action recommandée : le SEUL bouton principal de la fiche. `AUCUNE` = rien à faire maintenant. */
export type ActionPec = 'CONFIRMER' | 'APERCU_FACTURE' | 'IMPRIMER_FACTURE' | 'CORRIGER_ACCORD' | 'AUCUNE';

export interface EntreeEtapesPec {
  cycle: string;
  accord: string;
  /** Séances faites dans l'accord (compteur `faites`). */
  faites: number;
  /** Séances autorisées par la CNAM (compteur `autorisees`) et prescrites. */
  autorisees: number;
  prescrites: number;
  /** `INCONNUE` : l'écran ne lit pas la facture (la secrétaire n'a pas `FACTURE_PEC_GERER`, ou la lecture n'est pas finie). */
  facture: 'ACTIVE' | 'AUCUNE' | 'INCONNUE';
  numeroFacture?: string;
}

export interface VueEtapesPec {
  etapes: EtapeUi[];
  action: ActionPec;
  /** Texte sous le stepper quand on attend un tiers (« Rien à faire pour le moment... »). */
  texteAttenteCle: string | null;
}

const CYCLES_VALIDES = ['CONFIRMEE', 'DEPOSEE', 'REMBOURSEE'];

export function etapesPec(e: EntreeEtapesPec): VueEtapesPec {
  const dossierFait = CYCLES_VALIDES.includes(e.cycle);
  const accordRecu = e.accord === 'ACCORDEE' || e.accord === 'REDUITE';
  const refuse = e.accord === 'REFUSEE';
  const enAttente = e.accord === 'EN_ATTENTE';
  const factureActive = e.facture === 'ACTIVE';
  // Le total d'une PEC dont l'accord est reçu est le nombre AUTORISÉ ; avant, on compare au prescrit.
  const total = accordRecu ? e.autorisees : e.prescrites;
  const seancesFaites = dossierFait && accordRecu && total > 0 && e.faites >= total;
  const factureEnCours = e.facture !== 'INCONNUE' && !factureActive && seancesFaites;

  const dossier: EtapeUi = { code: 'DOSSIER', libelleCle: 'pec.etapes.DOSSIER', etat: dossierFait || factureActive ? 'fait' : 'en_cours' };
  const accord: EtapeUi = {
    code: 'ACCORD', libelleCle: 'pec.etapes.ACCORD',
    etat: accordRecu || (factureActive && !refuse && !enAttente) ? 'fait' : refuse ? 'bloque' : enAttente ? 'attente' : 'a_venir',
    ...(enAttente ? { detailCle: 'pec.etapes.accordAttendu' } : refuse ? { detailCle: 'pec.etapes.accordRefuse' } : {}),
  };
  const seancesActives = dossierFait && accordRecu;
  const seances: EtapeUi = {
    code: 'SEANCES', libelleCle: 'pec.etapes.SEANCES',
    // Une facture CNAM active vaut « séances faites » : le détail dit toujours « x sur y » (les séances faites depuis sont signalées par le panneau de facturation).
    etat: factureActive || seancesFaites ? 'fait' : seancesActives ? 'en_cours' : 'a_venir',
    ...(seancesActives || e.faites > 0 ? { detailCle: 'pec.etapes.seancesDetail', parametres: { faites: e.faites, total } } : {}),
  };
  const facture: EtapeUi = {
    code: 'FACTURE', libelleCle: 'pec.etapes.FACTURE',
    etat: factureActive ? 'fait' : factureEnCours ? 'en_cours' : 'a_venir',
    ...(factureActive ? { detailCle: 'pec.etapes.factureNumero', parametres: { numero: e.numeroFacture ?? '' } } : e.facture === 'INCONNUE' ? { detailCle: 'pec.etapes.factureReservee' } : {}),
  };

  let action: ActionPec = 'AUCUNE';
  if (refuse) action = 'CORRIGER_ACCORD';
  else if (!dossierFait) action = 'CONFIRMER';
  else if (factureActive) action = 'IMPRIMER_FACTURE';
  else if (factureEnCours) action = 'APERCU_FACTURE';

  return { etapes: [dossier, accord, seances, facture], action, texteAttenteCle: enAttente ? 'pec.etapes.texteAttente' : null };
}
