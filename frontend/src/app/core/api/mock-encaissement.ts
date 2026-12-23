import { HttpEvent } from '@angular/common/http';
import { Observable } from 'rxjs';
import { TARIF_MAX_MILLIMES } from '../../shared/montant/montant';
import { aujourdhuiCabinet, jourDe } from '../i18n/dates-cabinet';
import {
  Caisse, Encaissement, FactureRef, MODES_PAIEMENT, ModePaiement, MotifRegularisation, Paiement, PaiementEmis, Recu, Regularisation, SoldePatient, StatutEncaissement, TotauxParMode, TypeDocument,
} from './encaissement.models';
import { RefDeclaration } from './declaration.models';
import { Facture, MOTIFS_AVOIR, MotifAvoir } from './facture.models';
import { parametresMock } from './mock-agenda';
import { RdvMock, declarationDeFacture, encaissementDeSeance, facturesPecMock, gardeStatutSeance, pecParId, rdvs } from './mock-etat';
import { ok, probleme } from './mock-http';
import { ContexteMock, resumePatient } from './mock-patients';

// Mock du contrat S6a, tranches T1 à T8 (openapi v0.8.0) : ouvrir et lire un encaissement, émettre une facture, la lire, l'annuler par un avoir,
// payer (reçu OU facture au solde nul), annuler un paiement, reçu, caisse du jour, impayés, solde du patient, garde du statut de séance, correction.
// Importé uniquement par le mock : absent du build de production. DONNÉES ENTIÈREMENT FICTIVES. Les règles (part CNAM, document, arrondi de la TVA,
// numérotation, mode essai) imitent le serveur POUR LE MOCK. Le mode essai est celui du cabinet de démonstration (`facturationReelle` faux).

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

interface EncaissementMock {
  id: string;
  rendezVousId: string;
  patientId: string;
  pecId: string | null;
  horsAccord: boolean;
  debut: number;
  tarifTotalMillimes: number;
  partCnamMillimes: number;
  resteAChargeMillimes: number;
  statut: StatutEncaissement;
  typeDocument: TypeDocument;
  avertissements: 'TARIF_PEC_MANQUANT'[];
  version: number;
}

interface PaiementMock {
  id: string;
  encaissementId: string;
  patientId: string;
  type: 'PAIEMENT' | 'ANNULATION';
  montantMillimes: number;
  mode: ModePaiement;
  datePaiement: string;
  annulePaiementId: string | null;
  recuId: string | null;
  createdAt: string;
}

interface RecuMock {
  id: string;
  paiementId: string;
  encaissementId: string;
  annee: number;
  numero: number;
  statut: 'EMIS' | 'ANNULE';
}

// Tableaux mutés en place (jamais réassignés) : les tests du mock les lisent et les modifient.
export const encaissementsMock: EncaissementMock[] = [];
export const facturesMock: Facture[] = [];
export const paiementsMock: PaiementMock[] = [];
export const recusMock: RecuMock[] = [];
/** Dernier numéro alloué par suite : « essai|réel » et année (une seule suite pour les factures ET les avoirs). */
const compteurs = new Map<string, number>();
let seqEnc = 0;
let seqFacture = 0;
let seqPaiement = 0;
let seqRecu = 0;

const idEnc = (n: number): string => `60000000-0000-4000-8000-${String(n).padStart(12, '0')}`;
const idFacture = (n: number): string => `61000000-0000-4000-8000-${String(n).padStart(12, '0')}`;
const idPaiement = (n: number): string => `62000000-0000-4000-8000-${String(n).padStart(12, '0')}`;
const idRecu = (n: number): string => `63000000-0000-4000-8000-${String(n).padStart(12, '0')}`;

export function reinitialiserEncaissement(): void {
  encaissementsMock.length = 0;
  facturesMock.length = 0;
  paiementsMock.length = 0;
  recusMock.length = 0;
  compteurs.clear();
  seqEnc = 0;
  seqFacture = 0;
  seqPaiement = 0;
  seqRecu = 0;
}

interface Champ { field: string; code: string; params: Record<string, unknown> }
const e = (field: string, code: string): Champ => ({ field, code, params: {} });
const lire = (corps: unknown): Record<string, unknown> => (corps && typeof corps === 'object' ? (corps as Record<string, unknown>) : {});
const present = (v: unknown): boolean => v !== undefined && v !== null;

/** HT = (TTC x 10000 + (10000 + taux) / 2) / (10000 + taux) en entiers, TVA = TTC - HT (ADR-017 point 3, plan S6a 3.1). */
export function calculerHt(ttc: number, tauxBp: number): { ht: number; tva: number } {
  const diviseur = 10000 + tauxBp;
  const ht = Math.floor((ttc * 10000 + Math.floor(diviseur / 2)) / diviseur);
  return { ht, tva: ttc - ht };
}

export const numeroAffiche = (essai: boolean, numero: number, annee: number): string => `${essai ? 'E-' : ''}${String(numero).padStart(4, '0')}/${annee}`;

export function allouer(essai: boolean, annee: number): number {
  const cle = `${essai ? 'essai' : 'reel'}-${annee}`;
  const n = (compteurs.get(cle) ?? 0) + 1;
  compteurs.set(cle, n);
  return n;
}

/** Facture de l'encaissement : la facture ACTIVE (EMISE) sinon la dernière facture annulée ; jamais un avoir. */
const factureDe = (enc: EncaissementMock): Facture | undefined => {
  const siennes = facturesMock.filter((f) => f.encaissementId === enc.id && f.type === 'FACTURE');
  return siennes.find((f) => f.statut === 'EMISE') ?? siennes[siennes.length - 1];
};

const versRef = (f: Facture): FactureRef => ({ id: f.id, numeroAffiche: f.numeroAffiche, statut: f.statut, type: f.type, essai: f.essai });
const refDeclaration = (factureId: string): RefDeclaration | null => {
  const d = declarationDeFacture.de(factureId);
  return d ? { id: d.id, codeAffiche: d.codeAffiche, statut: d.statut, dateDepot: d.dateDepot ?? null } : null;
};

/** Signal calculé à la lecture (jamais stocké) : l'instantané (PEC, hors accord) diffère de l'état courant de la séance. */
function regularisationDe(enc: EncaissementMock): Regularisation {
  const r = rdvs.find((x) => x.id === enc.rendezVousId);
  if (!r) return { requise: false, motif: null };
  // Comme RegularisationCalcul (serveur) : on compare la PEC « effective » (nulle si hors accord), pas la PEC brute.
  const avant = enc.horsAccord ? null : enc.pecId;
  const apres = r.horsAccord ? null : r.pecId;
  let motif: MotifRegularisation | null = null;
  if (avant !== apres) {
    if (avant === null) motif = enc.pecId === null ? 'PEC_AJOUTEE' : enc.pecId === r.pecId ? 'HORS_ACCORD_MODIFIE' : 'PEC_CHANGEE';
    else if (apres === null) motif = r.pecId === null ? 'PEC_RETIREE' : r.pecId === enc.pecId ? 'HORS_ACCORD_MODIFIE' : 'PEC_CHANGEE';
    else motif = 'PEC_CHANGEE';
  }
  return { requise: motif !== null, motif };
}

const paiementsDe = (enc: EncaissementMock): PaiementMock[] => paiementsMock.filter((p) => p.encaissementId === enc.id);
const totalPaye = (enc: EncaissementMock): number => paiementsDe(enc).reduce((t, p) => t + (p.type === 'PAIEMENT' ? p.montantMillimes : -p.montantMillimes), 0);
const solde = (enc: EncaissementMock): number => enc.resteAChargeMillimes - totalPaye(enc);
const estAnnule = (p: PaiementMock): boolean => paiementsMock.some((x) => x.type === 'ANNULATION' && x.annulePaiementId === p.id);
const paiementActif = (enc: EncaissementMock): boolean => paiementsDe(enc).some((p) => p.type === 'PAIEMENT' && !estAnnule(p));
const versPaiement = (p: PaiementMock): Paiement => ({
  id: p.id, type: p.type, montantMillimes: p.montantMillimes, mode: p.mode, datePaiement: p.datePaiement, annulePaiementId: p.annulePaiementId, recuId: p.recuId, createdAt: p.createdAt,
});

/** D-69 : facture CNAM ACTIVE qui porte la séance (nul après l'avoir : la séance est libérée). */
function factureCnamDe(rdvId: string): FactureRef | null {
  const f = facturesPecMock.find((x) => x.type === 'FACTURE' && x.statut === 'EMISE' && x.lignes.some((l) => l.rendezVousId === rdvId));
  return f ? { id: f.id, numeroAffiche: f.numeroAffiche, statut: f.statut, type: f.type, essai: f.essai, declaration: refDeclaration(f.id) } : null;
}

function versEncaissement(enc: EncaissementMock): Encaissement {
  const p = resumePatient(enc.patientId);
  const f = factureDe(enc);
  return {
    id: enc.id, version: enc.version, rendezVousId: enc.rendezVousId, patient: { id: enc.patientId, nom: p?.nom ?? '', prenom: p?.prenom ?? '' },
    pecId: enc.pecId, horsAccord: enc.horsAccord, debutSeance: new Date(enc.debut).toISOString(), tarifTotalMillimes: enc.tarifTotalMillimes,
    partCnamMillimes: enc.partCnamMillimes, resteAChargeMillimes: enc.resteAChargeMillimes, totalPayeMillimes: totalPaye(enc), soldeMillimes: solde(enc),
    statut: enc.statut, typeDocument: enc.typeDocument, paiements: paiementsDe(enc).map(versPaiement), facture: f ? versRef(f) : null, factureCnam: factureCnamDe(enc.rendezVousId), regularisation: regularisationDe(enc),
    avertissements: regularisationDe(enc).requise ? [...enc.avertissements, 'PART_CNAM_A_REGULARISER'] : [...enc.avertissements],
  };
}

/** Instantané à l'ouverture : tarif, part CNAM (PEC non hors accord), reste, document (FACTURE si aucune PEC ou hors accord, sinon RECU). */
function figer(enc: EncaissementMock, r: RdvMock, tarif: number): void {
  const pec = pecParId(r.pecId);
  const avecPart = !!pec && !r.horsAccord;
  const tarifPec = avecPart ? (pec!.tarifCnamMillimes ?? null) : null;
  enc.pecId = r.pecId;
  enc.horsAccord = r.horsAccord;
  enc.tarifTotalMillimes = tarif;
  enc.partCnamMillimes = tarifPec ?? 0;
  enc.resteAChargeMillimes = Math.max(0, tarif - enc.partCnamMillimes);
  enc.typeDocument = !pec || r.horsAccord ? 'FACTURE' : 'RECU';
  enc.avertissements = avecPart && tarifPec === null ? ['TARIF_PEC_MANQUANT'] : [];
}

function ouvrir(ctx: ContexteMock): Observable<HttpEvent<unknown>> {
  const b = lire(ctx.req.body);
  const erreurs: Champ[] = [];
  const rdvId = b['rendezVousId'];
  if (!present(rdvId)) erreurs.push(e('rendezVousId', 'REQUIRED'));
  else if (typeof rdvId !== 'string' || !UUID.test(rdvId)) erreurs.push(e('rendezVousId', 'INVALID_FORMAT'));
  const t = b['tarifTotalMillimes'];
  if (present(t) && !(Number.isInteger(t) && (t as number) >= 1 && (t as number) <= TARIF_MAX_MILLIMES)) erreurs.push(e('tarifTotalMillimes', 'OUT_OF_RANGE'));
  const defaut = parametresMock().tarifSeanceDefautMillimes ?? null;
  if (!present(t) && defaut === null) erreurs.push(e('tarifTotalMillimes', 'REQUIRED'));
  if (erreurs.length) return probleme(400, 'VALIDATION_ERROR', erreurs);
  const r = rdvs.find((x) => x.id === rdvId);
  if (!r) return probleme(404, 'RESSOURCE_INTROUVABLE');
  if (r.statut !== 'EFFECTUE') return probleme(409, 'SEANCE_NON_EFFECTUEE');
  const tarif = present(t) ? (t as number) : defaut!;
  const existant = encaissementsMock.find((x) => x.rendezVousId === r.id);
  if (existant && existant.statut === 'OUVERTE') return ok(versEncaissement(existant)); // idempotent : 200, l'existant
  const enc: EncaissementMock = existant ?? {
    id: idEnc(++seqEnc), rendezVousId: r.id, patientId: r.patientId, pecId: null, horsAccord: false, debut: r.debut, tarifTotalMillimes: 0,
    partCnamMillimes: 0, resteAChargeMillimes: 0, statut: 'OUVERTE', typeDocument: 'FACTURE', avertissements: [], version: 0,
  };
  figer(enc, r, tarif);
  enc.statut = 'OUVERTE'; // réouverture d'un encaissement abandonné : nouvel instantané
  if (!existant) encaissementsMock.push(enc);
  ctx.auditer('CREATE_ENCAISSEMENT', 'ENCAISSEMENT', enc.patientId);
  return ok(versEncaissement(enc), 201);
}

/** Émet la facture de l'encaissement (TTC = reste à charge) : taux et émetteur copiés à l'instant (instantané), numéro alloué dans la suite d'essai ou réelle. */
function creerFacture(ctx: ContexteMock, enc: EncaissementMock): Facture {
  const params = parametresMock();
  const essai = !params.facturationReelle;
  const aujourdhui = aujourdhuiCabinet(params.fuseau);
  const annee = Number(aujourdhui.slice(0, 4));
  const taux = params.tauxTvaBp ?? 700;
  const { ht, tva } = calculerHt(enc.resteAChargeMillimes, taux);
  const p = resumePatient(enc.patientId);
  const numero = allouer(essai, annee);
  const f: Facture = {
    id: idFacture(++seqFacture), type: 'FACTURE', statut: 'EMISE', essai, annee, numero, numeroAffiche: numeroAffiche(essai, numero, annee),
    dateEmission: aujourdhui, datePrestation: jourDe(new Date(enc.debut), params.fuseau), encaissementId: enc.id, patientId: enc.patientId,
    factureOrigineId: null, motifAvoir: null, tauxTvaBp: taux, totalTtcMillimes: enc.resteAChargeMillimes, totalHtMillimes: ht, totalTvaMillimes: tva,
    clientNom: `${p?.prenom ?? ''} ${p?.nom ?? ''}`.trim(), emetteurNom: 'Cabinet Démo (fictif)',
    emetteurIdentifiantFiscal: params.identifiantFiscal ?? null, emetteurAdresse: params.adresse ?? null,
  };
  facturesMock.push(f);
  ctx.auditer('CREATE_FACTURE', 'FACTURE', enc.patientId);
  return f;
}

function emettre(ctx: ContexteMock, enc: EncaissementMock): Observable<HttpEvent<unknown>> {
  const active = factureDe(enc);
  if (active && active.statut === 'EMISE') return ok(active); // idempotent : 200, aucun numéro consommé
  if (enc.typeDocument !== 'FACTURE') return probleme(409, 'DOCUMENT_NON_FACTURABLE');
  if (enc.statut !== 'OUVERTE') return probleme(409, 'ENCAISSEMENT_ABANDONNE');
  return ok(creerFacture(ctx, enc), 201);
}

function avoir(ctx: ContexteMock, origine: Facture): Observable<HttpEvent<unknown>> {
  const motif = lire(ctx.req.body)['motif'];
  if (!present(motif)) return probleme(400, 'VALIDATION_ERROR', [e('motif', 'REQUIRED')]);
  if (!(MOTIFS_AVOIR as readonly unknown[]).includes(motif)) return probleme(400, 'VALIDATION_ERROR', [e('motif', 'INVALID')]);
  if (origine.type !== 'FACTURE' || origine.statut !== 'EMISE') return probleme(409, 'FACTURE_DEJA_ANNULEE');
  const numero = allouer(origine.essai, origine.annee);
  const a: Facture = {
    ...origine, id: idFacture(++seqFacture), type: 'AVOIR', statut: 'EMISE', numero, numeroAffiche: numeroAffiche(origine.essai, numero, origine.annee),
    dateEmission: aujourdhuiCabinet(parametresMock().fuseau), factureOrigineId: origine.id, motifAvoir: motif as MotifAvoir,
    totalTtcMillimes: -origine.totalTtcMillimes, totalHtMillimes: -origine.totalHtMillimes, totalTvaMillimes: -origine.totalTvaMillimes,
  };
  origine.statut = 'ANNULEE'; // seul champ qui change sur un document émis
  facturesMock.push(a);
  ctx.auditer('CREATE_AVOIR', 'FACTURE', origine.patientId);
  return ok(a, 201);
}

const JOUR = /^\d{4}-\d{2}-\d{2}$/;

/** Reçu du paiement : numéro R-0001/année alloué dans une suite séparée des factures (document non fiscal, jamais de TVA). */
function creerRecu(enc: EncaissementMock, p: PaiementMock, annee: number): RecuMock {
  const cle = `recu-${annee}`;
  const numero = (compteurs.get(cle) ?? 0) + 1;
  compteurs.set(cle, numero);
  const r: RecuMock = { id: idRecu(++seqRecu), paiementId: p.id, encaissementId: enc.id, annee, numero, statut: 'EMIS' };
  recusMock.push(r);
  return r;
}

function versRecu(r: RecuMock): Recu {
  const enc = encaissementsMock.find((x) => x.id === r.encaissementId)!;
  const p = paiementsMock.find((x) => x.id === r.paiementId)!;
  const pat = resumePatient(enc.patientId);
  return {
    id: r.id, encaissementId: r.encaissementId, annee: r.annee, numero: r.numero, numeroAffiche: `R-${String(r.numero).padStart(4, '0')}/${r.annee}`, statut: r.statut,
    patient: { id: enc.patientId, nom: pat?.nom ?? '', prenom: pat?.prenom ?? '' }, debutSeance: new Date(enc.debut).toISOString(),
    montantMillimes: p.montantMillimes, mode: p.mode, datePaiement: p.datePaiement, mentionCle: 'recu.mention',
  };
}

function payer(ctx: ContexteMock, enc: EncaissementMock): Observable<HttpEvent<unknown>> {
  const b = lire(ctx.req.body);
  const erreurs: Champ[] = [];
  const m = b['montantMillimes'];
  if (!present(m)) erreurs.push(e('montantMillimes', 'REQUIRED'));
  else if (!(Number.isInteger(m) && (m as number) >= 1 && (m as number) <= solde(enc))) erreurs.push(e('montantMillimes', 'OUT_OF_RANGE'));
  if (!present(b['mode'])) erreurs.push(e('mode', 'REQUIRED'));
  else if (!(MODES_PAIEMENT as readonly unknown[]).includes(b['mode'])) erreurs.push(e('mode', 'INVALID'));
  if (!present(b['version'])) erreurs.push(e('version', 'REQUIRED'));
  if (erreurs.length) return probleme(400, 'VALIDATION_ERROR', erreurs);
  if (b['version'] !== enc.version) return probleme(409, 'VERSION_CONFLICT');
  if (enc.statut !== 'OUVERTE') return probleme(409, 'ENCAISSEMENT_ABANDONNE');
  if (rdvs.find((x) => x.id === enc.rendezVousId)?.statut !== 'EFFECTUE') return probleme(409, 'SEANCE_NON_EFFECTUEE');
  const params = parametresMock();
  const jour = aujourdhuiCabinet(params.fuseau);
  const p: PaiementMock = {
    id: idPaiement(++seqPaiement), encaissementId: enc.id, patientId: enc.patientId, type: 'PAIEMENT', montantMillimes: m as number, mode: b['mode'] as ModePaiement,
    datePaiement: jour, annulePaiementId: null, recuId: null, createdAt: new Date().toISOString(),
  };
  paiementsMock.push(p);
  enc.version += 1;
  let recu: Recu | null = null;
  let facture: Facture | null = null;
  if (enc.typeDocument === 'RECU') {
    const r = creerRecu(enc, p, Number(jour.slice(0, 4)));
    p.recuId = r.id;
    recu = versRecu(r);
  } else if (solde(enc) === 0 && factureDe(enc)?.statut !== 'EMISE') {
    facture = creerFacture(ctx, enc); // même opération : facture au solde nul, aucun reçu
  }
  ctx.auditer('CREATE_PAIEMENT', 'PAIEMENT', enc.patientId);
  const corps: PaiementEmis = { paiement: versPaiement(p), recu, facture, encaissement: versEncaissement(enc) };
  return ok(corps, 201);
}

function annulerPaiement(ctx: ContexteMock, p: PaiementMock): Observable<HttpEvent<unknown>> {
  if (p.type !== 'PAIEMENT' || estAnnule(p)) return probleme(409, 'PAIEMENT_DEJA_ANNULE');
  const enc = encaissementsMock.find((x) => x.id === p.encaissementId)!;
  const a: PaiementMock = {
    id: idPaiement(++seqPaiement), encaissementId: enc.id, patientId: enc.patientId, type: 'ANNULATION', montantMillimes: p.montantMillimes, mode: p.mode,
    datePaiement: aujourdhuiCabinet(parametresMock().fuseau), annulePaiementId: p.id, recuId: null, createdAt: new Date().toISOString(),
  };
  paiementsMock.push(a);
  const recu = recusMock.find((r) => r.paiementId === p.id);
  if (recu) recu.statut = 'ANNULE'; // numéro conservé
  enc.version += 1;
  ctx.auditer('CANCEL_PAIEMENT', 'PAIEMENT', enc.patientId);
  const corps: PaiementEmis = { paiement: versPaiement(a), recu: recu ? versRecu(recu) : null, facture: null, encaissement: versEncaissement(enc) };
  return ok(corps);
}

function caisse(ctx: ContexteMock): Observable<HttpEvent<unknown>> {
  const brut = ctx.req.params.get('date');
  const jour = brut ?? aujourdhuiCabinet(parametresMock().fuseau);
  if (brut !== null && !JOUR.test(brut)) return probleme(400, 'VALIDATION_ERROR', [e('date', 'INVALID_FORMAT')]);
  if (jour < '2000-01-01' || jour > '2100-12-31') return probleme(400, 'VALIDATION_ERROR', [e('date', 'OUT_OF_RANGE')]);
  const lignes = paiementsMock.filter((p) => p.datePaiement === jour);
  const totaux: TotauxParMode = { ESPECES: 0, CHEQUE: 0, VIREMENT: 0 };
  for (const p of lignes) totaux[p.mode] += p.type === 'PAIEMENT' ? p.montantMillimes : -p.montantMillimes;
  const corps: Caisse = {
    date: jour, totauxParMode: totaux, totalGeneralMillimes: totaux.ESPECES + totaux.CHEQUE + totaux.VIREMENT,
    lignes: lignes.map((p) => {
      const pat = resumePatient(p.patientId);
      return { paiement: versPaiement(p), patient: { id: p.patientId, nom: pat?.nom ?? '', prenom: pat?.prenom ?? '' } };
    }),
  };
  ctx.auditer('READ_CAISSE', 'CAISSE', null);
  return ok(corps);
}

function impayes(ctx: ContexteMock): Observable<HttpEvent<unknown>> {
  const q = ctx.req.params;
  const page = Number(q.get('page') ?? 0);
  const size = Number(q.get('size') ?? 20);
  const erreurs: Champ[] = [];
  if (!Number.isInteger(page) || page < 0) erreurs.push(e('page', 'OUT_OF_RANGE'));
  if (!Number.isInteger(size) || size < 1 || size > 100) erreurs.push(e('size', 'OUT_OF_RANGE'));
  if (erreurs.length) return probleme(400, 'VALIDATION_ERROR', erreurs);
  const seulementSolde = q.get('soldeRestant') === 'true';
  const patientId = q.get('patientId');
  const tous = encaissementsMock
    .filter((x) => (!seulementSolde || (x.statut === 'OUVERTE' && solde(x) > 0)) && (!patientId || x.patientId === patientId))
    .sort((a, b) => a.debut - b.debut);
  const corps = { content: tous.slice(page * size, (page + 1) * size).map(versEncaissement), page, size, totalElements: tous.length };
  ctx.auditer('LIST_IMPAYES', 'ENCAISSEMENT', patientId);
  return ok(corps);
}

function soldePatient(ctx: ContexteMock, patientId: string): Observable<HttpEvent<unknown>> {
  if (!UUID.test(patientId) || !resumePatient(patientId)) return probleme(404, 'RESSOURCE_INTROUVABLE');
  const siens = encaissementsMock.filter((x) => x.patientId === patientId && x.statut === 'OUVERTE');
  const impayesDuPatient = siens.filter((x) => solde(x) > 0);
  const corps: SoldePatient = {
    totalNonPayeMillimes: impayesDuPatient.reduce((t, x) => t + solde(x), 0),
    encaissementsImpayes: impayesDuPatient.length,
    seancesAEncaisser: rdvs.filter((r) => r.patientId === patientId && r.statut === 'EFFECTUE' && !siens.some((x) => x.rendezVousId === r.id)).length,
    encaissementsARegulariser: siens.filter((x) => regularisationDe(x).requise).length,
  };
  ctx.auditer('READ_ENCAISSEMENT', 'ENCAISSEMENT', patientId);
  return ok(corps);
}

/** Re-fige l'instantané d'après l'état COURANT de la séance ; refusé tant qu'un paiement non annulé ou une facture active existe. */
function corriger(ctx: ContexteMock, enc: EncaissementMock): Observable<HttpEvent<unknown>> {
  const b = lire(ctx.req.body);
  const erreurs: Champ[] = [];
  if (!present(b['version'])) erreurs.push(e('version', 'REQUIRED'));
  const t = b['tarifTotalMillimes'];
  if (present(t) && !(Number.isInteger(t) && (t as number) >= 1 && (t as number) <= TARIF_MAX_MILLIMES)) erreurs.push(e('tarifTotalMillimes', 'OUT_OF_RANGE'));
  if (erreurs.length) return probleme(400, 'VALIDATION_ERROR', erreurs);
  if (b['version'] !== enc.version) return probleme(409, 'VERSION_CONFLICT');
  if (paiementActif(enc)) return probleme(409, 'ENCAISSEMENT_NON_CORRIGEABLE', undefined, { raison: 'PAIEMENT_ACTIF' });
  const f = factureDe(enc);
  if (f && f.type === 'FACTURE' && f.statut === 'EMISE') return probleme(409, 'ENCAISSEMENT_NON_CORRIGEABLE', undefined, { raison: 'FACTURE_ACTIVE' });
  const r = rdvs.find((x) => x.id === enc.rendezVousId);
  if (!r) return probleme(404, 'RESSOURCE_INTROUVABLE');
  figer(enc, r, present(t) ? (t as number) : enc.tarifTotalMillimes);
  enc.version += 1;
  ctx.auditer('UPDATE_ENCAISSEMENT', 'ENCAISSEMENT', enc.patientId);
  return ok(versEncaissement(enc));
}

// Garde du statut de séance (T8) : branchée sur le mock de l'agenda (quitter EFFECTUE).
gardeStatutSeance.verifier = (rdvId) => {
  const enc = encaissementsMock.find((x) => x.rendezVousId === rdvId);
  if (!enc) return null;
  if (paiementActif(enc)) return 'SEANCE_ENCAISSEE';
  const f = factureDe(enc);
  return f && f.type === 'FACTURE' && f.statut === 'EMISE' ? 'SEANCE_FACTUREE' : null;
};
gardeStatutSeance.quitter = (rdvId) => {
  const enc = encaissementsMock.find((x) => x.rendezVousId === rdvId);
  if (enc && enc.statut === 'OUVERTE') enc.statut = 'ABANDONNEE'; // sans paiement ni facture actifs : créance abandonnée
};

// D-120 : le paiement de la séance, pour l'agenda. Statut calculé comme le serveur : AUCUN (rien d'encaissé net), PARTIEL, SOLDE (solde nul, reste à charge nul compris).
encaissementDeSeance.de = (rdvId) => {
  const enc = encaissementsMock.find((x) => x.rendezVousId === rdvId);
  if (!enc || enc.statut !== 'OUVERTE') return null;
  const s = Math.max(0, solde(enc));
  return { statut: s === 0 ? 'SOLDE' : totalPaye(enc) > 0 ? 'PARTIEL' : 'AUCUN', soldeMillimes: s };
};

export function traiterEncaissement(ctx: ContexteMock): Observable<HttpEvent<unknown>> | null {
  const { req, path, moi } = ctx;
  const peut = (perm: string) => moi.permissions.includes(perm as (typeof moi.permissions)[number]);
  const methode = (m: string, f: () => Observable<HttpEvent<unknown>>) => (req.method === m ? f() : probleme(405, 'METHODE_NON_SUPPORTEE'));

  if (path === '/caisse') return peut('ENCAISSER') ? methode('GET', () => caisse(ctx)) : probleme(403, 'ACCES_REFUSE');
  const solde$ = /^\/patients\/([^/]+)\/solde$/.exec(path);
  if (solde$) return peut('ENCAISSER') ? methode('GET', () => soldePatient(ctx, solde$[1])) : probleme(403, 'ACCES_REFUSE');
  const recu$ = /^\/recus\/([^/]+)$/.exec(path);
  if (recu$) {
    if (!peut('ENCAISSER')) return probleme(403, 'ACCES_REFUSE');
    const r = UUID.test(recu$[1]) ? recusMock.find((x) => x.id === recu$[1]) : undefined;
    if (!r) return probleme(404, 'RESSOURCE_INTROUVABLE');
    return methode('GET', () => {
      ctx.auditer('READ_RECU', 'RECU', encaissementsMock.find((x) => x.id === r.encaissementId)?.patientId ?? null);
      return ok(versRecu(r));
    });
  }
  const annulation$ = /^\/paiements\/([^/]+)\/annulation$/.exec(path);
  if (annulation$) {
    if (!peut('ENCAISSER')) return probleme(403, 'ACCES_REFUSE');
    if (!peut('ENCAISSEMENT_ANNULER')) return probleme(403, 'ACCES_REFUSE');
    const p = UUID.test(annulation$[1]) ? paiementsMock.find((x) => x.id === annulation$[1]) : undefined;
    if (!p) return probleme(404, 'RESSOURCE_INTROUVABLE');
    return methode('POST', () => annulerPaiement(ctx, p));
  }

  const m = /^\/(encaissements|factures)(?:\/([^/]+))?(?:\/(facture|avoir|paiements|corriger))?$/.exec(path);
  if (!m) return null;
  const [, ressource, id, action] = m;
  // `a-ouvrir` (priorité P2) n'est pas servi par ce mock.
  if (id === 'a-ouvrir') return null;
  if (!peut('ENCAISSER')) return probleme(403, 'ACCES_REFUSE');
  if (ressource === 'encaissements' && !id) {
    if (req.method === 'GET') return impayes(ctx);
    return req.method === 'POST' ? ouvrir(ctx) : probleme(405, 'METHODE_NON_SUPPORTEE');
  }
  if (!UUID.test(id ?? '')) return probleme(404, 'RESSOURCE_INTROUVABLE');
  if (ressource === 'encaissements') {
    const enc = encaissementsMock.find((x) => x.id === id);
    if (!action) {
      if (req.method !== 'GET') return probleme(405, 'METHODE_NON_SUPPORTEE');
      if (!enc) return probleme(404, 'RESSOURCE_INTROUVABLE');
      ctx.auditer('READ_ENCAISSEMENT', 'ENCAISSEMENT', enc.patientId);
      return ok(versEncaissement(enc));
    }
    if (req.method !== 'POST' || action === 'avoir') return probleme(405, 'METHODE_NON_SUPPORTEE');
    if (action === 'corriger' && !peut('ENCAISSEMENT_ANNULER')) return probleme(403, 'ACCES_REFUSE');
    if (!enc) return probleme(404, 'RESSOURCE_INTROUVABLE');
    if (action === 'facture') return emettre(ctx, enc);
    if (action === 'paiements') return payer(ctx, enc);
    return corriger(ctx, enc);
  }
  const f = facturesMock.find((x) => x.id === id);
  if (!action) {
    if (req.method !== 'GET') return probleme(405, 'METHODE_NON_SUPPORTEE');
    if (!f) return probleme(404, 'RESSOURCE_INTROUVABLE');
    ctx.auditer('READ_FACTURE', 'FACTURE', f.patientId);
    return ok(f);
  }
  if (action !== 'avoir' || req.method !== 'POST') return probleme(405, 'METHODE_NON_SUPPORTEE');
  if (!peut('ENCAISSEMENT_ANNULER')) return probleme(403, 'ACCES_REFUSE');
  return f ? avoir(ctx, f) : probleme(404, 'RESSOURCE_INTROUVABLE');
}
