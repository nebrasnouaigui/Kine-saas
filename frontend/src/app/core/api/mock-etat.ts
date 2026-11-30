import { EncaissementSeance, PraticienResume, ResumePec, StatutRendezVous } from './agenda.models';
import { FacturePec } from './facture-pec.models';
import { Compteurs, QualitePec, StatutAccord, StatutCycle } from './pec.models';

// État partagé des mocks agenda (S3) et PEC (S4) : un seul endroit pour les rendez-vous, séries et PEC, afin que les compteurs
// calculés (ADR-024) et le rattachement restent cohérents sans import circulaire entre mock-agenda.ts et mock-pec.ts.
// Importé uniquement par le mock : absent du build de production. DONNÉES FICTIVES.

export const KINE_PRATICIEN_ID = '10000000-0000-4000-8000-000000000001';
export const PRATICIEN_UNIQUE: PraticienResume = { id: KINE_PRATICIEN_ID, nom: 'Démo', prenom: 'Kiné' };

export interface RdvMock {
  id: string;
  serieId: string | null;
  patientId: string;
  praticienId: string;
  debut: number;
  fin: number;
  statut: StatutRendezVous;
  pecId: string | null;
  horsAccord: boolean;
  version: number;
}

export interface SerieMock {
  id: string;
  patientId: string;
  praticienId: string;
  nombre: number;
  dureeMinutes: number;
  /** yyyy-MM-dd (jour du cabinet). */
  dateDebut: string;
  pecId: string | null;
}

export interface PecMock {
  id: string;
  patientId: string;
  responsableId: string;
  bureauCnam: string;
  annee: number;
  numeroOrdre: number;
  qualite: QualitePec | null;
  affiliationRacine: string | null;
  affiliationCle: string | null;
  nomAssure: string | null;
  nbPrescrites: number;
  nbAutorisees: number;
  statutAccord: StatutAccord;
  statutCycle: StatutCycle;
  tarifCnamMillimes: number | null;
  frequenceParSemaine: number | null;
  referenceOrdonnance: string | null;
  version: number;
  createdAt: string;
}

// Tableaux mutés en place (jamais réassignés) : les deux modules partagent les mêmes références.
export const rdvs: RdvMock[] = [];
export const series: SerieMock[] = [];
export const pecs: PecMock[] = [];
export const praticiens: PraticienResume[] = [PRATICIEN_UNIQUE];

/** Seuil unique côté serveur (alerte si restantes <= 2). */
export const SEUIL_ALERTE = 2;

export const pecParId = (id: string | null | undefined): PecMock | undefined => (id ? pecs.find((p) => p.id === id) : undefined);

export const codePec = (p: Pick<PecMock, 'bureauCnam' | 'annee' | 'numeroOrdre'>): string =>
  `${p.bureauCnam}/${p.annee}/${String(p.numeroOrdre).padStart(4, '0')}`;

/** Compteurs calculés à la lecture, jamais stockés (ADR-024). */
export function compteursDe(p: PecMock): Compteurs {
  const siens = rdvs.filter((r) => r.pecId === p.id);
  const faites = siens.filter((r) => r.statut === 'EFFECTUE' && !r.horsAccord).length;
  const horsAccord = siens.filter((r) => r.statut === 'EFFECTUE' && r.horsAccord).length;
  const planifiees = siens.filter((r) => r.statut === 'PLANIFIE').length;
  const enAttente = p.statutAccord === 'EN_ATTENTE';
  const restantes = enAttente ? null : Math.max(0, p.nbAutorisees - faites);
  return {
    prescrites: p.nbPrescrites, autorisees: p.nbAutorisees, faites, horsAccord, planifiees, restantes,
    aPlanifier: restantes === null ? null : Math.max(0, restantes - planifiees),
    depassement: enAttente ? 0 : Math.max(0, faites - p.nbAutorisees),
    alerte: restantes !== null && restantes <= SEUIL_ALERTE,
  };
}

export function resumePecDe(pecId: string | null): ResumePec | null {
  const p = pecParId(pecId);
  if (!p) return null;
  const c = compteursDe(p);
  return { id: p.id, code: codePec(p), statutAccord: p.statutAccord, restantes: c.restantes, alerte: c.alerte };
}

/** Places « normales » encore disponibles (0 si accord refusé ou épuisé) ; accord en attente : jamais hors accord. */
export function placesPec(p: PecMock): { accordEnAttente: boolean; places: number } {
  return { accordEnAttente: p.statutAccord === 'EN_ATTENTE', places: Math.max(0, p.nbAutorisees - compteursDe(p).faites) };
}

/**
 * Garde du statut d'une séance (S6a T8) : le mock des encaissements s'y branche au chargement, sans import circulaire avec le mock de l'agenda.
 * `verifier` renvoie le code d'erreur 409 à servir pour quitter EFFECTUE (SEANCE_ENCAISSEE, SEANCE_FACTUREE) ou null ; `quitter` abandonne la créance
 * ouverte quand la séance quitte effectivement EFFECTUE.
 */
export const gardeStatutSeance: { verifier: (rdvId: string) => string | null; quitter: (rdvId: string) => void } = {
  verifier: () => null,
  quitter: () => undefined,
};

/**
 * D-120 (contrat 0.10.0) : paiement d'une séance pour l'agenda. Branché par le mock des encaissements (même technique que `gardeStatutSeance`, sans import circulaire).
 * Nul sans créance OUVERTE (séance non effectuée, jamais encaissée, abandonnée).
 */
export const encaissementDeSeance: { de: (rdvId: string) => EncaissementSeance | null } = { de: () => null };

// S6b lot 2 : factures CNAM (contrat 0.9.0). État partagé pour que les gardes de l'agenda (statut, détachement) et de la PEC (réouverture) voient la facture
// sans import circulaire. Une séance est « facturée » tant qu'elle figure sur une facture CNAM ACTIVE (FACTURE EMISE) : l'avoir libère ses séances.
export const facturesPecMock: FacturePec[] = [];

export const facturePecActive = (pecId: string): FacturePec | undefined =>
  facturesPecMock.find((f) => f.pecId === pecId && f.type === 'FACTURE' && f.statut === 'EMISE');

/**
 * S7a (H7a-8) : déclaration ACTIVE qui contient une facture (brouillon, confirmée ou plus) ; nulle sinon. Branché par le mock des déclarations (même technique que `gardeStatutSeance`,
 * sans import circulaire) : l'avoir est refusé (FACTURE_DECLAREE) et `FactureRef.declaration` est renseigné tant que le lien n'est pas retiré.
 */
export const declarationDeFacture: { de: (factureId: string) => { id: string; statut: string; codeAffiche: string | null; dateDepot?: string | null } | null } = { de: () => null };

export const seanceSurFacturePec = (rdvId: string): boolean =>
  facturesPecMock.some((f) => f.type === 'FACTURE' && f.statut === 'EMISE' && f.lignes.some((l) => l.rendezVousId === rdvId));
