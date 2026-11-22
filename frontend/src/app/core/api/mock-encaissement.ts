import { HttpEvent } from '@angular/common/http';
import { Observable } from 'rxjs';
import { TARIF_MAX_MILLIMES } from '../../shared/montant/montant';
import { aujourdhuiCabinet, jourDe } from '../i18n/dates-cabinet';
import { Encaissement, FactureRef, MotifRegularisation, Regularisation, StatutEncaissement, TypeDocument } from './encaissement.models';
import { Facture, MOTIFS_AVOIR, MotifAvoir } from './facture.models';
import { parametresMock } from './mock-agenda';
import { RdvMock, pecParId, rdvs } from './mock-etat';
import { ok, probleme } from './mock-http';
import { ContexteMock, resumePatient } from './mock-patients';

// Mock du contrat S6a, tranches T1 à T3 (openapi v0.8.0) : ouvrir et lire un encaissement, émettre une facture, la lire, l'annuler par un avoir.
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
  avertissements: ('TARIF_PEC_MANQUANT')[];
  version: number;
}

// Tableaux mutés en place (jamais réassignés) : les tests du mock les lisent et les modifient.
export const encaissementsMock: EncaissementMock[] = [];
export const facturesMock: Facture[] = [];
/** Dernier numéro alloué par suite : « essai|réel » et année (une seule suite pour les factures ET les avoirs). */
const compteurs = new Map<string, number>();
let seqEnc = 0;
let seqFacture = 0;

const idEnc = (n: number): string => `60000000-0000-4000-8000-${String(n).padStart(12, '0')}`;
const idFacture = (n: number): string => `61000000-0000-4000-8000-${String(n).padStart(12, '0')}`;

export function reinitialiserEncaissement(): void {
  encaissementsMock.length = 0;
  facturesMock.length = 0;
  compteurs.clear();
  seqEnc = 0;
  seqFacture = 0;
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

const numeroAffiche = (essai: boolean, numero: number, annee: number): string => `${essai ? 'E-' : ''}${String(numero).padStart(4, '0')}/${annee}`;

function allouer(essai: boolean, annee: number): number {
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

function versEncaissement(enc: EncaissementMock): Encaissement {
  const p = resumePatient(enc.patientId);
  const f = factureDe(enc);
  return {
    id: enc.id, version: enc.version, rendezVousId: enc.rendezVousId, patient: { id: enc.patientId, nom: p?.nom ?? '', prenom: p?.prenom ?? '' },
    pecId: enc.pecId, horsAccord: enc.horsAccord, debutSeance: new Date(enc.debut).toISOString(), tarifTotalMillimes: enc.tarifTotalMillimes,
    partCnamMillimes: enc.partCnamMillimes, resteAChargeMillimes: enc.resteAChargeMillimes, totalPayeMillimes: 0, soldeMillimes: enc.resteAChargeMillimes,
    statut: enc.statut, typeDocument: enc.typeDocument, paiements: [], facture: f ? versRef(f) : null, regularisation: regularisationDe(enc),
    avertissements: [...enc.avertissements],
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

function emettre(ctx: ContexteMock, enc: EncaissementMock): Observable<HttpEvent<unknown>> {
  const active = factureDe(enc);
  if (active && active.statut === 'EMISE') return ok(active); // idempotent : 200, aucun numéro consommé
  if (enc.typeDocument !== 'FACTURE') return probleme(409, 'DOCUMENT_NON_FACTURABLE');
  if (enc.statut !== 'OUVERTE') return probleme(409, 'ENCAISSEMENT_ABANDONNE');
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
  return ok(f, 201);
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

export function traiterEncaissement(ctx: ContexteMock): Observable<HttpEvent<unknown>> | null {
  const { req, path, moi } = ctx;
  const m = /^\/(encaissements|factures)(?:\/([^/]+))?(?:\/(facture|avoir))?$/.exec(path);
  if (!m) return null;
  const [, ressource, id, action] = m;
  const peut = (perm: string) => moi.permissions.includes(perm as (typeof moi.permissions)[number]);
  // Les chemins de T4 à T9 (a-ouvrir, paiements, corriger...) ne sont pas servis par ce mock.
  if (id === 'a-ouvrir') return null;
  if (!peut('ENCAISSER')) return probleme(403, 'ACCES_REFUSE');
  if (ressource === 'encaissements' && !id) return req.method === 'POST' ? ouvrir(ctx) : probleme(405, 'METHODE_NON_SUPPORTEE');
  if (!UUID.test(id ?? '')) return probleme(404, 'RESSOURCE_INTROUVABLE');
  if (ressource === 'encaissements') {
    const enc = encaissementsMock.find((x) => x.id === id);
    if (!action) {
      if (req.method !== 'GET') return probleme(405, 'METHODE_NON_SUPPORTEE');
      if (!enc) return probleme(404, 'RESSOURCE_INTROUVABLE');
      ctx.auditer('READ_ENCAISSEMENT', 'ENCAISSEMENT', enc.patientId);
      return ok(versEncaissement(enc));
    }
    if (action !== 'facture' || req.method !== 'POST') return probleme(405, 'METHODE_NON_SUPPORTEE');
    return enc ? emettre(ctx, enc) : probleme(404, 'RESSOURCE_INTROUVABLE');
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
