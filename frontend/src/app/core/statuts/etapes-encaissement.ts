import { formaterDt } from '../api/pec.models';
import { EtapeUi } from '../../shared/ui/etapes.component';
import { EntreeStatutEncaissement, LigneStatutEncaissement, statutEncaissement } from './statut-encaissement';

/**
 * Stepper de l'encaissement (U3b.6) : « Séance faite », « Payée », « Document remis ». Il se déduit du statut d'encaissement du module de statuts
 * (`statutEncaissement`), jamais d'un second calcul. Un seul bouton principal par cas ; reste à charge 0 : aucun bouton de paiement.
 * L'étape « Document remis » reste « en cours » tant que le cabinet n'a pas remis le document : l'application ne sait pas qu'il a été remis.
 */
export type ActionPrincipaleEncaissement = 'ENCAISSER' | 'ENCAISSER_RESTE' | 'REMETTRE_FACTURE' | 'IMPRIMER_RECU' | 'ROUVRIR' | 'AUCUNE';

export interface VueEtapesEncaissement {
  statut: LigneStatutEncaissement;
  etapes: EtapeUi[];
  action: ActionPrincipaleEncaissement;
  /** Texte d'appoint sous le stepper (reste à charge nul). */
  texteCle: string | null;
}

export function etapesEncaissement(e: EntreeStatutEncaissement, formater: (millimes: number) => string = formaterDt): VueEtapesEncaissement {
  const statut = statutEncaissement(e);
  const faite: EtapeUi = { code: 'FAITE', libelleCle: 'encaissement.etapes.FAITE', etat: 'fait' };
  const payee = (etat: EtapeUi['etat'], extra: Partial<EtapeUi> = {}): EtapeUi => ({ code: 'PAYEE', libelleCle: 'encaissement.etapes.PAYEE', etat, ...extra });
  const document = (etat: EtapeUi['etat'], extra: Partial<EtapeUi> = {}): EtapeUi => ({ code: 'DOCUMENT', libelleCle: 'encaissement.etapes.DOCUMENT', etat, ...extra });
  const reste = { detailCle: 'encaissement.etapes.resteAPayer', parametres: { montant: formater(e.soldeMillimes ?? e.resteAChargeMillimes ?? 0) } };

  switch (statut.code) {
    case 'A_ENCAISSER':
      return { statut, etapes: [faite, payee('en_cours'), document('a_venir')], action: 'ENCAISSER', texteCle: null };
    case 'RIEN_PAYE':
    case 'PAIEMENT_ANNULE':
      return { statut, etapes: [faite, payee('en_cours', reste), document('a_venir')], action: 'ENCAISSER', texteCle: null };
    case 'PARTIEL':
      return { statut, etapes: [faite, payee('en_cours', reste), document('a_venir')], action: 'ENCAISSER_RESTE', texteCle: null };
    case 'PAYE': {
      const recu = statut.action === 'IMPRIMER_RECU';
      return {
        statut, etapes: [faite, payee('fait'), document('en_cours', { detailCle: recu ? 'encaissement.etapes.recuARemettre' : 'encaissement.etapes.factureARemettre' })],
        action: recu ? 'IMPRIMER_RECU' : 'REMETTRE_FACTURE', texteCle: null,
      };
    }
    case 'ABANDONNE':
      return { statut, etapes: [faite, payee('a_venir'), document('a_venir')], action: 'ROUVRIR', texteCle: null };
    case 'RIEN_A_PAYER':
      return {
        statut, etapes: [faite, payee('a_venir', { detailCle: 'encaissement.etapes.aucunPaiement' }), document('a_venir')], action: 'AUCUNE', texteCle: 'encaissement.etapes.rienAPayerTexte',
      };
    default:
      return { statut, etapes: [faite, payee('a_venir'), document('a_venir')], action: 'AUCUNE', texteCle: null };
  }
}
