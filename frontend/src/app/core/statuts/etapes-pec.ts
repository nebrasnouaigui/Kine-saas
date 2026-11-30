import { EtapeUi } from '../../shared/ui/etapes.component';
import { jourFr } from './etapes-declaration';

/**
 * Stepper de la PEC (U3b.1) : « Dossier », « Accord CNAM », « Séances faites », « Facture CNAM ». UNE table de décision, aucune règle métier ajoutée :
 * le front nomme les états que le serveur a déjà décidés (cycle, accord, compteurs, facture active).
 * Une étape qui attend un tiers (la réponse de la CNAM) est « en attente » avec un texte et ne porte JAMAIS le bouton principal.
 */
export type CodeEtapePec = 'DOSSIER' | 'ACCORD' | 'SEANCES' | 'FACTURE' | 'DECLARATION';

/** Action recommandée : le SEUL bouton principal de la fiche. `AUCUNE` = rien à faire maintenant. */
export type ActionPec = 'CONFIRMER' | 'APERCU_FACTURE' | 'IMPRIMER_FACTURE' | 'DECLARER' | 'CORRIGER_ACCORD' | 'AUCUNE';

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
  /**
   * S7a (D14) : PRÉSENT seulement pour un compte qui a `DECLARATION_GERER` (le kiné) ; la secrétaire garde ses 4 étapes. `essai` et `declaree` décrivent la facture
   * ACTIVE (`FactureRef`) : `declaree` est la déclaration active qui la contient, nulle sinon.
   */
  declaration?: { essai: boolean; declaree: { statut: string; codeAffiche?: string | null; dateDepot?: string | null } | null };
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

  const declaration = e.declaration ? etapeDeclaration(e.declaration, factureActive) : null;

  let action: ActionPec = 'AUCUNE';
  if (refuse) action = 'CORRIGER_ACCORD';
  else if (!dossierFait) action = 'CONFIRMER';
  else if (factureActive) action = declaration?.aAjouter ? 'DECLARER' : 'IMPRIMER_FACTURE';
  else if (factureEnCours) action = 'APERCU_FACTURE';

  return { etapes: declaration ? [dossier, accord, seances, facture, declaration.etape] : [dossier, accord, seances, facture], action, texteAttenteCle: enAttente ? 'pec.etapes.texteAttente' : null };
}

/**
 * Étape « Déclaration » (S7a, kiné seul). `aAjouter` = facture RÉELLE active hors déclaration : seul cas où « Ajouter à une déclaration » devient le bouton principal
 * (une facture d'essai, déjà déclarée ou d'un statut inconnu ne le propose JAMAIS ; le serveur reste l'autorité).
 */
function etapeDeclaration(d: NonNullable<EntreeEtapesPec['declaration']>, factureActive: boolean): { etape: EtapeUi; aAjouter: boolean } {
  const base = { code: 'DECLARATION', libelleCle: 'pec.etapes.DECLARATION' };
  if (!factureActive) return { etape: { ...base, etat: 'a_venir' }, aAjouter: false };
  if (d.essai) return { etape: { ...base, etat: 'a_venir', detailCle: 'pec.etapes.declarationEssai' }, aAjouter: false };
  if (!d.declaree) return { etape: { ...base, etat: 'en_cours', detailCle: 'pec.etapes.declarationAAjouter' }, aAjouter: true };
  switch (d.declaree.statut) {
    case 'BROUILLON':
      return { etape: { ...base, etat: 'en_cours', detailCle: 'pec.etapes.declarationBrouillon' }, aAjouter: false };
    case 'CONFIRMEE':
      return { etape: { ...base, etat: 'en_cours', detailCle: 'pec.etapes.declarationConfirmee' }, aAjouter: false };
    case 'DEPOSEE':
    case 'TERMINEE':
      return {
        etape: d.declaree.dateDepot
          ? { ...base, etat: 'fait', detailCle: 'pec.etapes.declarationDeposeeLe', parametres: { date: jourFr(d.declaree.dateDepot), code: d.declaree.codeAffiche ?? '' } }
          : { ...base, etat: 'fait', detailCle: 'pec.etapes.declarationDeposeeSansDate', parametres: { code: d.declaree.codeAffiche ?? '' } },
        aAjouter: false,
      };
    default:
      return { etape: { ...base, etat: 'a_venir' }, aAjouter: false };
  }
}
