// Types alignés à la main sur docs/architecture/openapi.yaml v0.3 (partie S2, tag patients), ADR-011.
import { Probleme } from './models';

export type TypePiece = 'CIN' | 'PASSEPORT';
export const TYPES_PIECE: readonly TypePiece[] = ['CIN', 'PASSEPORT'];

export type TypeAssure = 'ASSURE_PRINCIPAL' | 'AYANT_DROIT';
export const TYPES_ASSURE: readonly TypeAssure[] = ['ASSURE_PRINCIPAL', 'AYANT_DROIT'];

/** Champs qui rendent la fiche « incomplète » (signal non bloquant). Une valeur future est tolérée. */
export const CHAMPS_MANQUANTS_CONNUS = ['PIECE_IDENTITE', 'PRESCRIPTEUR_OU_PATHOLOGIE'] as const;
export type ChampManquant = (typeof CHAMPS_MANQUANTS_CONNUS)[number] | (string & {});

/** Texte de consentement provisoire (H8, QO-41) : la version est stockée, le texte reste remplaçable. */
export const VERSION_TEXTE_CONSENTEMENT = '2026-11-BROUILLON';

export interface PatientEcriture {
  nom: string;
  prenom: string;
  dateNaissance: string | null;
  telephone: string;
  adresse: string | null;
  typePiece: TypePiece | null;
  numeroPiece: string | null;
  numeroAffiliation: string | null;
  typeAssure: TypeAssure | null;
  pathologie: string | null;
  medecinPrescripteur: string | null;
}

export interface PatientModification extends PatientEcriture {
  version: number;
}

export interface PatientResume {
  id: string;
  nom: string;
  prenom: string;
  telephone: string;
  dateNaissance: string | null;
  consentementRecueilli: boolean;
  champsManquants: ChampManquant[];
}

export interface Consentement {
  id: string;
  versionTexte: string;
  recueilliLe: string;
  recueilliParId: string;
  recueilliParNom: string;
  retireLe: string | null;
}

export interface Patient extends PatientResume, PatientEcriture {
  version: number;
  consentement: Consentement | null;
  createdAt?: string;
}

export interface PagePatientResume {
  content: PatientResume[];
  page: number;
  size: number;
  totalElements: number;
}

export interface PatientsRecherche {
  q?: string;
  page: number;
  size: number;
}

export type ChampEnDoublon = 'PIECE' | 'AFFILIATION';

/** 409 DOUBLON_PATIENT : extensions à la racine du problem+json. */
export interface ProblemeDoublon extends Probleme {
  patientsExistants?: PatientResume[];
  champsEnDoublon?: (ChampEnDoublon | (string & {}))[];
}
