import { HttpEvent } from '@angular/common/http';
import { Observable } from 'rxjs';
import { aujourdhuiCabinet } from '../i18n/dates-cabinet';
import {
  ADeclarer, ADeclarerItem, ADeclarerResume, Declaration, DeclarationResume, FactureIncomplete, FacturesImprimablesDeclaration, LigneDeclaration, MAX_FACTURES_PAR_AJOUT,
  MAX_FACTURES_PAR_DECLARATION, MemoiresImprimablesDeclaration, RefDeclaration,
} from './declaration.models';
import { FacturePec } from './facture-pec.models';
import { definirFacturationReelleMock, parametresMock } from './mock-agenda';
import { declarationDeFacture, facturesPecMock, pecParId } from './mock-etat';
import { ok, probleme } from './mock-http';
import { CENTRES_MOCK, memoireDe } from './mock-pec';
import { ContexteMock } from './mock-patients';

// Mock du contrat S7a lots 1 et 2 (openapi 0.13.0) : déclarations, factures à déclarer, ajout et retrait, garde d'avoir, confirmation (code DEC), dépôt (PEC « Déposée »), clôture, impressions
// en lot, fichier (404). MÊMES codes d'erreur et mêmes extensions que le serveur (ordre des refus d'un ajout : 404, DECLARATION_FIGEE, puis par facture HORS_CNAM, NON_DECLARABLE, ESSAI,
// DEJA_DECLAREE, BUREAU_DIFFERENT, enfin DECLARATION_PLEINE ; confirmation : 404, TRANSITION_INTERDITE, DECLARATION_VIDE, DECLARATION_INCOMPLETE ; dépôt : 404, TRANSITION_INTERDITE,
// 400 dateDepot, DECLARATION_INCOMPLETE ; clôture : 404, TRANSITION_INTERDITE).
// Le cabinet de démonstration est en MODE ESSAI : toutes ses factures sont d'essai, rien n'est déclarable ; `?mock=reel` (ou `semerFacturesReellesMock`) simule un cabinet en facturation réelle.
// Importé uniquement par le mock. DONNÉES ENTIÈREMENT FICTIVES.

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const SEUIL_DEFAUT = 30;
const MAX_A_DECLARER = 500;

interface Champ { field: string; code: string; params: Record<string, unknown> }
const e = (field: string, code: string): Champ => ({ field, code, params: {} });
const lire = (corps: unknown): Record<string, unknown> => (corps && typeof corps === 'object' ? (corps as Record<string, unknown>) : {});
const present = (v: unknown): boolean => v !== undefined && v !== null;

interface DeclarationMock {
  id: string; bureauCnam: string; statut: string; creeeLe: string; creeParNom: string;
  code: { annee: number; mois: number; numero: number } | null; confirmeeLe: string | null; jourConfirmation: string | null; dateDepot: string | null; termineeLe: string | null;
}
/** Lien facture-déclaration : ajout seul, `retiree` marque le retrait (jamais supprimé, ADR-031). */
interface LienMock { declarationId: string; factureId: string; retiree: boolean }

const declarations: DeclarationMock[] = [];
const liens: LienMock[] = [];
let seqDeclaration = 0;
let seqFacture = 0;
/** Suite des codes DEC par ANNÉE du cabinet, sans trou : un refus ne consomme aucun numéro (le numéro est alloué en dernier). */
const suiteDec = new Map<number, number>();
const idDeclaration = (n: number): string => `81000000-0000-4000-8000-${String(n).padStart(12, '0')}`;
const idFactureMock = (n: number): string => `65000000-0000-4000-8000-${String(n).padStart(12, '0')}`;

const bureauDe = (f: FacturePec): string => f.pecCode.split('/')[0];
const lienActif = (factureId: string): LienMock | undefined => liens.find((l) => l.factureId === factureId && !l.retiree);
const liensDe = (d: DeclarationMock): LienMock[] => liens.filter((l) => l.declarationId === d.id && !l.retiree);
const factureDe = (id: string): FacturePec | undefined => facturesPecMock.find((f) => f.id === id);
const codeAfficheDe = (d: DeclarationMock): string | null =>
  d.code ? `DEC/${String(d.code.mois).padStart(2, '0')}/${d.code.annee}/${String(d.code.numero).padStart(3, '0')}` : null;

/** Même prédicat que le serveur : FACTURE, EMISE, liée à une PEC, PAS d'essai, hors de toute déclaration active. */
const proposable = (f: FacturePec): boolean => f.type === 'FACTURE' && f.statut === 'EMISE' && !f.essai && !!f.pecId && !lienActif(f.id);

export function reinitialiserDeclaration(): void {
  declarations.length = 0;
  liens.length = 0;
  seqDeclaration = 0;
  seqFacture = 0;
  suiteDec.clear();
}

// L'avoir d'une facture dans une déclaration est refusé (H7a-8) : branché au mock des factures PEC et des aperçus (même technique que `gardeStatutSeance`).
declarationDeFacture.de = (factureId) => {
  const l = lienActif(factureId);
  const d = l ? declarations.find((x) => x.id === l.declarationId) : undefined;
  return d ? { id: d.id, statut: d.statut, codeAffiche: codeAfficheDe(d), dateDepot: d.dateDepot } : null;
};

const jourMoins = (jours: number): string => {
  const [a, m, j] = aujourdhuiCabinet(parametresMock().fuseau).split('-').map(Number);
  return new Date(Date.UTC(a, m - 1, j - jours)).toISOString().slice(0, 10);
};

/** Ajoute une facture CNAM fictive (115,000 TTC, 107,477 HT, 7,523 TVA) et renvoie son identifiant. */
export function ajouterFactureReelleMock(o: {
  numero: number; bureau: string; essai?: boolean; statut?: 'EMISE' | 'ANNULEE'; type?: 'FACTURE' | 'AVOIR'; joursDepuisDerniereSeance?: number; pecId?: string; client?: string; hors?: boolean;
}): string {
  const essai = o.essai ?? false;
  const signe = o.type === 'AVOIR' ? -1 : 1;
  const annee = Number(aujourdhuiCabinet(parametresMock().fuseau).slice(0, 4));
  const pec = o.pecId ? pecParId(o.pecId) : undefined;
  const id = idFactureMock(++seqFacture + 1000);
  const code = pec ? `${pec.bureauCnam}/${pec.annee}/${String(pec.numeroOrdre).padStart(4, '0')}` : `${o.bureau}/${annee}/${String(o.numero).padStart(4, '0')}`;
  const derniere = jourMoins(o.joursDepuisDerniereSeance ?? 12);
  const f: FacturePec = {
    id, type: o.type ?? 'FACTURE', essai, annee, numero: o.numero, numeroAffiche: `${essai ? 'E-' : ''}${String(o.numero).padStart(4, '0')}/${annee}`, statut: o.statut ?? 'EMISE',
    dateEmission: jourMoins(1), pecId: o.hors ? '' : (o.pecId ?? idFactureMock(5000 + seqFacture)), pecCode: code, patientId: pec?.patientId ?? '30000000-0000-4000-8000-000000000001',
    clientNom: o.client ?? 'Patient Fictif', praticienNom: 'Kiné Démo', base: 'PART_CNAM', nbSeances: 10, datePremiereSeance: jourMoins((o.joursDepuisDerniereSeance ?? 12) + 30),
    dateDerniereSeance: derniere, tauxTvaBp: 700, totalTtcMillimes: signe * 115000, totalHtMillimes: signe * 107477, totalTvaMillimes: signe * 7523, lignes: [],
    emetteurNom: 'Cabinet Démo (fictif)', emetteurIdentifiantFiscal: null, emetteurAdresse: null, factureOrigineId: null, factureOrigineNumeroAffiche: null, motifAvoir: null,
  };
  facturesPecMock.push(f);
  return id;
}

/**
 * Cabinet en FACTURATION RÉELLE avec trois factures CNAM à déclarer (0001 et 0003 du bureau 99, 0004 du bureau 13 ; la première date de 45 jours : en alerte au seuil de 30)
 * et une facture d'essai (E-0001, jamais proposée). La 0001 est celle de la PEC de démonstration du bureau 99 (la fiche PEC la montre).
 */
export function semerFacturesReellesMock(): void {
  definirFacturationReelleMock(true);
  // La PEC de la facture 0001 doit être confirmée avec un accord (une facture CNAM n'existe pas autrement) : la fiche et le dépôt la voient « Confirmée ».
  const pec4 = pecParId('50000000-0000-4000-8000-000000000004');
  if (pec4) Object.assign(pec4, { statutCycle: 'CONFIRMEE', statutAccord: 'ACCORDEE', nbAutorisees: 10 });
  ajouterFactureReelleMock({ numero: 1, bureau: '99', joursDepuisDerniereSeance: 45, pecId: '50000000-0000-4000-8000-000000000004', client: 'Hela Imaginaire' });
  ajouterFactureReelleMock({ numero: 3, bureau: '99', joursDepuisDerniereSeance: 12, client: 'Sami Exemple' });
  ajouterFactureReelleMock({ numero: 4, bureau: '13', joursDepuisDerniereSeance: 5, pecId: '50000000-0000-4000-8000-000000000002', client: 'Leila Factice' });
  ajouterFactureReelleMock({ numero: 1, bureau: '13', essai: true, joursDepuisDerniereSeance: 3, pecId: '50000000-0000-4000-8000-000000000001', client: 'Karim Bidon' });
}

const seuil = (): number => parametresMock().seuilAlerteDeclarationJours ?? SEUIL_DEFAUT;

function ligneDe(f: FacturePec): LigneDeclaration {
  const pec = pecParId(f.pecId);
  return {
    factureId: f.id, numeroAffiche: f.numeroAffiche, dateEmission: f.dateEmission, clientNom: f.clientNom, pecId: f.pecId, pecCode: f.pecCode, bureauCnam: bureauDe(f), nbSeances: f.nbSeances,
    datePremiereSeance: f.datePremiereSeance, dateDerniereSeance: f.dateDerniereSeance, frequenceParSemaine: pec ? pec.frequenceParSemaine : null, totalTtcMillimes: f.totalTtcMillimes,
  };
}

function itemDe(f: FacturePec): ADeclarerItem {
  const [a, m, j] = aujourdhuiCabinet(parametresMock().fuseau).split('-').map(Number);
  const [fa, fm, fj] = f.dateDerniereSeance.split('-').map(Number);
  const anciennete = Math.round((Date.UTC(a, m - 1, j) - Date.UTC(fa, fm - 1, fj)) / 86_400_000);
  return { ...ligneDe(f), ancienneteJours: anciennete, enAlerte: anciennete > seuil() };
}

const trier = (items: ADeclarerItem[]): ADeclarerItem[] => [...items].sort((a, b) => a.bureauCnam.localeCompare(b.bureauCnam) || a.numeroAffiche.localeCompare(b.numeroAffiche));

function aDeclarer(bureau?: string): ADeclarer {
  const toutes = facturesPecMock.filter(proposable);
  const choisies = bureau ? toutes.filter((f) => bureauDe(f) === bureau) : toutes;
  const items = trier(choisies.map(itemDe));
  return {
    seuilJours: seuil(), modeEssai: !parametresMock().facturationReelle, nbEssaiIgnorees: facturesPecMock.filter((f) => f.type === 'FACTURE' && f.statut === 'EMISE' && f.essai && !!f.pecId && !lienActif(f.id)).length,
    tronque: items.length > MAX_A_DECLARER, nbAutreBureau: bureau ? toutes.length - choisies.length : null, items: items.slice(0, MAX_A_DECLARER),
  };
}

const refDeclaration = (factureId: string): RefDeclaration | null => {
  const d = declarationDeFacture.de(factureId);
  return d ? { id: d.id, codeAffiche: d.codeAffiche, statut: d.statut, dateDepot: d.dateDepot ?? null } : null;
};
export { refDeclaration as refDeclarationMock };

function vue(d: DeclarationMock): Declaration {
  const factures = liensDe(d).map((l) => factureDe(l.factureId)).filter((f): f is FacturePec => !!f).sort((a, b) => a.numeroAffiche.localeCompare(b.numeroAffiche));
  const somme = (cle: 'totalTtcMillimes' | 'totalHtMillimes' | 'totalTvaMillimes') => factures.reduce((n, f) => n + f[cle], 0);
  return {
    id: d.id, code: d.code, codeAffiche: codeAfficheDe(d), statut: d.statut, bureauCnam: d.bureauCnam, avertissements: CENTRES_MOCK.some((c) => c.code === d.bureauCnam) ? [] : ['BUREAU_CNAM_INCONNU'],
    creeeLe: d.creeeLe, creeParNom: d.creeParNom, confirmeeLe: d.confirmeeLe, dateDepot: d.dateDepot, termineeLe: d.termineeLe,
    resume: { nbFactures: factures.length, totalTtcMillimes: somme('totalTtcMillimes'), totalHtMillimes: somme('totalHtMillimes'), totalTvaMillimes: somme('totalTvaMillimes') }, lignes: factures.map(ligneDe),
  };
}

function resumeDe(d: DeclarationMock): DeclarationResume {
  const v = vue(d);
  return { id: d.id, code: d.code, codeAffiche: v.codeAffiche, statut: d.statut, bureauCnam: d.bureauCnam, creeeLe: d.creeeLe, nbFactures: v.resume.nbFactures, totalTtcMillimes: v.resume.totalTtcMillimes };
}

/** Valide `bureauCnam` : requis (espaces ignorés), 10 caractères au plus. */
function bureauSaisi(corps: unknown): { bureau: string } | { erreur: Observable<never> } {
  const brut = lire(corps)['bureauCnam'];
  const bureau = typeof brut === 'string' ? brut.trim() : '';
  if (!bureau) return { erreur: probleme(400, 'VALIDATION_ERROR', [e('bureauCnam', 'REQUIRED')]) };
  if (bureau.length > 10) return { erreur: probleme(400, 'VALIDATION_ERROR', [e('bureauCnam', 'INVALID_LENGTH')]) };
  return { bureau };
}

function ajouter(ctx: ContexteMock, d: DeclarationMock): Observable<HttpEvent<unknown>> {
  const ids = lire(ctx.req.body)['factureIds'];
  if (!present(ids)) return probleme(400, 'VALIDATION_ERROR', [e('factureIds', 'REQUIRED')]);
  if (!Array.isArray(ids) || ids.length < 1 || ids.length > MAX_FACTURES_PAR_AJOUT) return probleme(400, 'VALIDATION_ERROR', [e('factureIds', 'OUT_OF_RANGE')]);
  const uniques = [...new Set(ids.map(String))];
  const factures = uniques.map((id) => (UUID.test(id) ? factureDe(id) : undefined));
  if (factures.some((f) => !f)) return probleme(404, 'RESSOURCE_INTROUVABLE'); // inconnu, d'un autre cabinet ou pas une facture (un reçu)
  if (d.statut !== 'BROUILLON') return probleme(409, 'DECLARATION_FIGEE', undefined, { statut: d.statut });
  for (const f of factures as FacturePec[]) {
    if (!f.pecId) return probleme(409, 'FACTURE_HORS_CNAM');
    if (f.type === 'AVOIR') return probleme(409, 'FACTURE_NON_DECLARABLE', undefined, { raison: 'AVOIR' });
    if (f.statut === 'ANNULEE') return probleme(409, 'FACTURE_NON_DECLARABLE', undefined, { raison: 'ANNULEE' });
    if (f.essai) return probleme(409, 'FACTURE_ESSAI_NON_DECLARABLE');
    const l = lienActif(f.id);
    if (l) {
      const cible = declarations.find((x) => x.id === l.declarationId)!;
      return probleme(409, 'FACTURE_DEJA_DECLAREE', undefined, {
        raison: cible.statut === 'BROUILLON' ? 'BROUILLON' : 'FIGEE', declarationId: cible.id, ...(codeAfficheDe(cible) ? { codeAffiche: codeAfficheDe(cible) } : {}),
      });
    }
    if (bureauDe(f) !== d.bureauCnam) return probleme(409, 'BUREAU_DIFFERENT', undefined, { bureauDeclaration: d.bureauCnam, bureauFacture: bureauDe(f) });
  }
  if (liensDe(d).length + factures.length > MAX_FACTURES_PAR_DECLARATION) return probleme(409, 'DECLARATION_PLEINE');
  for (const f of factures as FacturePec[]) liens.push({ declarationId: d.id, factureId: f.id, retiree: false });
  ctx.auditer('UPDATE_DECLARATION', 'DECLARATION', null);
  return ok(vue(d));
}

function retirer(ctx: ContexteMock, d: DeclarationMock, factureId: string): Observable<HttpEvent<unknown>> {
  const lien = UUID.test(factureId) ? liensDe(d).find((l) => l.factureId === factureId) : undefined;
  if (!lien) return probleme(404, 'RESSOURCE_INTROUVABLE');
  if (d.statut !== 'BROUILLON') return probleme(409, 'DECLARATION_FIGEE', undefined, { statut: d.statut });
  lien.retiree = true; // le lien est CONSERVÉ ; la facture, son numéro et ses montants ne changent pas
  ctx.auditer('UPDATE_DECLARATION', 'DECLARATION', null);
  return ok(vue(d));
}

const jourCabinet = (): string => aujourdhuiCabinet(parametresMock().fuseau);
const ISO_JOUR = /^(\d{4})-(\d{2})-(\d{2})$/;
const jourValide = (v: string): boolean => {
  const m = ISO_JOUR.exec(v);
  if (!m) return false;
  const t = new Date(Date.UTC(+m[1], +m[2] - 1, +m[3]));
  return t.getUTCFullYear() === +m[1] && t.getUTCMonth() === +m[2] - 1 && t.getUTCDate() === +m[3];
};

/** Raison pour laquelle une facture liée n'est plus déclarable à la confirmation (même ordre que le serveur : HORS_CNAM, AVOIR, ANNULEE, ESSAI, BUREAU_DIFFERENT). */
function raisonIncomplete(f: FacturePec, d: DeclarationMock): string | null {
  if (!f.pecId) return 'HORS_CNAM';
  if (f.type === 'AVOIR') return 'AVOIR';
  if (f.statut === 'ANNULEE') return 'ANNULEE';
  if (f.essai) return 'ESSAI';
  return bureauDe(f) !== d.bureauCnam ? 'BUREAU_DIFFERENT' : null;
}
const facturesLiees = (d: DeclarationMock): FacturePec[] =>
  liensDe(d).map((l) => factureDe(l.factureId)).filter((f): f is FacturePec => !!f).sort((a, b) => a.numeroAffiche.localeCompare(b.numeroAffiche));
const incomplete = (liste: FactureIncomplete[]) => probleme(409, 'DECLARATION_INCOMPLETE', undefined, { factures: liste });

function confirmer(ctx: ContexteMock, d: DeclarationMock): Observable<HttpEvent<unknown>> {
  if (d.statut !== 'BROUILLON') return probleme(409, 'TRANSITION_INTERDITE');
  const factures = facturesLiees(d);
  if (factures.length === 0) return probleme(409, 'DECLARATION_VIDE');
  const refus = factures.flatMap((f) => {
    const raison = raisonIncomplete(f, d);
    return raison ? [{ factureId: f.id, raison }] : [];
  });
  if (refus.length) return incomplete(refus);
  // Le numéro est alloué EN DERNIER (aucun refus n'en consomme) : année et mois du fuseau du cabinet.
  const [annee, mois] = jourCabinet().split('-').map(Number);
  const numero = (suiteDec.get(annee) ?? 0) + 1;
  suiteDec.set(annee, numero);
  d.code = { annee, mois, numero };
  d.statut = 'CONFIRMEE';
  d.confirmeeLe = new Date().toISOString();
  d.jourConfirmation = jourCabinet();
  ctx.auditer('TRANSITION_DECLARATION', 'DECLARATION', null);
  return ok(vue(d));
}

function deposer(ctx: ContexteMock, d: DeclarationMock): Observable<HttpEvent<unknown>> {
  if (d.statut !== 'CONFIRMEE') return probleme(409, 'TRANSITION_INTERDITE');
  const brut = lire(ctx.req.body)['dateDepot'];
  const aujourdhui = jourCabinet();
  let jour = aujourdhui;
  if (present(brut)) {
    if (typeof brut !== 'string' || !jourValide(brut)) return probleme(400, 'VALIDATION_ERROR', [e('dateDepot', 'INVALID_FORMAT')]);
    const min = d.jourConfirmation ?? aujourdhui;
    if (brut > aujourdhui || brut < min) return probleme(400, 'VALIDATION_ERROR', [{ field: 'dateDepot', code: 'OUT_OF_RANGE', params: { min, max: aujourdhui } }]);
    jour = brut;
  }
  const factures = facturesLiees(d);
  // Tout ou rien : une PEC qui n'est pas « confirmée » (seul cycle déposable) arrête le dépôt, rien n'est écrit.
  const refus = factures.flatMap((f) => {
    const pec = pecParId(f.pecId);
    return pec && pec.statutCycle !== 'CONFIRMEE' ? [{ factureId: f.id, raison: 'PEC_NON_DEPOSABLE' }] : [];
  });
  if (refus.length) return incomplete(refus);
  for (const f of factures) {
    const pec = pecParId(f.pecId);
    if (pec) {
      pec.statutCycle = 'DEPOSEE';
      pec.version += 1;
    }
  }
  d.statut = 'DEPOSEE';
  d.dateDepot = jour;
  ctx.auditer('TRANSITION_DECLARATION', 'DECLARATION', null);
  return ok(vue(d));
}

/** Clôture manuelle : AUCUN effet sur les PEC ni les factures (jamais « remboursée », H7a-3). */
function cloturer(ctx: ContexteMock, d: DeclarationMock): Observable<HttpEvent<unknown>> {
  if (d.statut !== 'DEPOSEE') return probleme(409, 'TRANSITION_INTERDITE');
  d.statut = 'TERMINEE';
  d.termineeLe = new Date().toISOString();
  ctx.auditer('TRANSITION_DECLARATION', 'DECLARATION', null);
  return ok(vue(d));
}

function facturesImprimables(ctx: ContexteMock, d: DeclarationMock): Observable<HttpEvent<unknown>> {
  const factures = facturesLiees(d);
  ctx.auditer('READ_DECLARATION', 'DECLARATION', null);
  for (const f of factures) ctx.auditer('READ_FACTURE', 'FACTURE', f.patientId);
  const corps: FacturesImprimablesDeclaration = { declaration: vue(d), factures };
  return ok(corps);
}

/** Un mémoire par PEC (dédoublonné), dans l'ordre des factures. Une PEC inconnue du mock (facture de démonstration seule) reçoit un mémoire vide aux informations de la facture. */
function memoires(ctx: ContexteMock, d: DeclarationMock): Observable<HttpEvent<unknown>> {
  const vus = new Set<string>();
  const liste = facturesLiees(d)
    .filter((f) => !vus.has(f.pecId) && !!vus.add(f.pecId))
    .map((f) => {
      const pec = pecParId(f.pecId);
      ctx.auditer('READ_MEMOIRE_SEANCES', 'PEC', f.patientId);
      if (pec) return memoireDe(pec);
      const [prenom, ...reste] = f.clientNom.split(' ');
      return {
        patient: { id: f.patientId, nom: reste.join(' ') || f.clientNom, prenom: reste.length ? prenom : '' }, pecCode: f.pecCode, praticienNom: f.praticienNom, cabinetNom: f.emetteurNom,
        dateEdition: jourCabinet(), seances: [], nbSeances: 0, premiereSeance: null, derniereSeance: null, frequenceParSemaine: null, nbHorsAccordNonInclues: 0,
      };
    });
  ctx.auditer('READ_DECLARATION', 'DECLARATION', null);
  const corps: MemoiresImprimablesDeclaration = { declaration: vue(d), memoires: liste };
  return ok(corps);
}

export function traiterDeclaration(ctx: ContexteMock): Observable<HttpEvent<unknown>> | null {
  const { req, path, moi } = ctx;
  const concerne = path === '/declarations' || path.startsWith('/declarations/') || path === '/factures-a-declarer' || path === '/factures-a-declarer/resume';
  if (!concerne) return null;
  if (!moi.permissions.includes('DECLARATION_GERER')) return probleme(403, 'ACCES_REFUSE');

  if (path === '/factures-a-declarer' && req.method === 'GET') {
    ctx.auditer('LIST_A_DECLARER', 'DECLARATION', null);
    return ok(aDeclarer());
  }
  if (path === '/factures-a-declarer/resume' && req.method === 'GET') {
    const a = aDeclarer();
    const r: ADeclarerResume = { seuilJours: a.seuilJours, nbADeclarer: a.items.length, nbEnAlerte: a.items.filter((i) => i.enAlerte).length, modeEssai: a.modeEssai };
    return ok(r);
  }
  if (path === '/declarations' && req.method === 'POST') {
    const b = bureauSaisi(req.body);
    if ('erreur' in b) return b.erreur;
    const d: DeclarationMock = {
      id: idDeclaration(++seqDeclaration), bureauCnam: b.bureau, statut: 'BROUILLON', creeeLe: new Date().toISOString(), creeParNom: `${moi.prenom ?? ''} ${moi.nom}`.trim(),
      code: null, confirmeeLe: null, jourConfirmation: null, dateDepot: null, termineeLe: null,
    };
    declarations.push(d);
    ctx.auditer('CREATE_DECLARATION', 'DECLARATION', null);
    return ok(vue(d), 201);
  }
  if (path === '/declarations' && req.method === 'GET') {
    const q = req.params;
    const page = Number(q.get('page') ?? 0);
    const size = Number(q.get('size') ?? 20);
    const statut = q.get('statut');
    const toutes = [...declarations].reverse().filter((d) => !statut || d.statut === statut);
    ctx.auditer('LIST_DECLARATION', 'DECLARATION', null);
    return ok({ content: toutes.slice(page * size, (page + 1) * size).map(resumeDe), page, size, totalElements: toutes.length });
  }

  const m = /^\/declarations\/([^/]+)(?:\/(bureau|factures-proposees|factures|confirmation|depot|cloture|factures-imprimables|memoires-seances|fichier)(?:\/([^/]+)\/retrait)?)?$/.exec(path);
  if (!m) return probleme(404, 'RESSOURCE_INTROUVABLE');
  // Permissions DOUBLES des impressions (le serveur les vérifie AVANT de chercher la déclaration).
  const impression = m[2] === 'factures-imprimables' ? 'FACTURE_PEC_GERER' : m[2] === 'memoires-seances' ? 'MEMOIRE_SEANCES_LIRE' : null;
  if (impression && !moi.permissions.includes(impression)) return probleme(403, 'ACCES_REFUSE');
  const d = UUID.test(m[1]) ? declarations.find((x) => x.id === m[1]) : undefined;
  if (!d) return probleme(404, 'RESSOURCE_INTROUVABLE');
  const [, , sous, factureId] = m;

  if (!sous && req.method === 'GET') {
    ctx.auditer('READ_DECLARATION', 'DECLARATION', null);
    return ok(vue(d));
  }
  if (sous === 'bureau' && req.method === 'PUT') {
    const b = bureauSaisi(req.body);
    if ('erreur' in b) return b.erreur;
    if (d.statut !== 'BROUILLON') return probleme(409, 'DECLARATION_FIGEE', undefined, { statut: d.statut });
    if (liensDe(d).length > 0) return probleme(409, 'DECLARATION_NON_VIDE');
    d.bureauCnam = b.bureau;
    ctx.auditer('UPDATE_DECLARATION', 'DECLARATION', null);
    return ok(vue(d));
  }
  if (sous === 'factures-proposees' && req.method === 'GET') {
    ctx.auditer('LIST_A_DECLARER', 'DECLARATION', null);
    return ok(aDeclarer(d.bureauCnam));
  }
  if (sous === 'confirmation' && req.method === 'POST') return confirmer(ctx, d);
  if (sous === 'depot' && req.method === 'POST') return deposer(ctx, d);
  if (sous === 'cloture' && req.method === 'POST') return cloturer(ctx, d);
  if (sous === 'factures-imprimables' && req.method === 'GET') return facturesImprimables(ctx, d);
  if (sous === 'memoires-seances' && req.method === 'GET') return memoires(ctx, d);
  if (sous === 'fichier' && req.method === 'GET') return probleme(404, 'RESSOURCE_INTROUVABLE'); // drapeau `kine.declaration.fichier.actif` faux : S7b
  if (sous === 'factures' && factureId && req.method === 'POST') return retirer(ctx, d, factureId);
  if (sous === 'factures' && !factureId && req.method === 'POST') return ajouter(ctx, d);
  return probleme(405, 'METHODE_NON_SUPPORTEE');
}
