import { Encaissement, Paiement } from '../../core/api/encaissement.models';

/** Un paiement est annulé quand une écriture ANNULATION le vise. */
export const estPaiementAnnule = (e: Pick<Encaissement, 'paiements'>, p: Paiement): boolean =>
  p.type === 'PAIEMENT' && e.paiements.some((x) => x.type === 'ANNULATION' && x.annulePaiementId === p.id);

/** Vrai quand rien n'est payé net et qu'un paiement a été annulé : « Paiement annulé » (tableau 2.4), calculé à la lecture. */
export const statutPaiementsAnnules = (e: Pick<Encaissement, 'paiements' | 'totalPayeMillimes'>): boolean =>
  e.totalPayeMillimes <= 0 && e.paiements.some((p) => estPaiementAnnule(e, p));
