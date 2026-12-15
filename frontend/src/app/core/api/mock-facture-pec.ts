import { HttpEvent } from '@angular/common/http';
import { Observable } from 'rxjs';
import { aujourdhuiCabinet } from '../i18n/dates-cabinet';
import { FacturePec } from './facture-pec.models';
import { MOTIFS_AVOIR, MotifAvoir } from './facture.models';
import { parametresMock } from './mock-agenda';
import { allouer, calculerHt, numeroAffiche } from './mock-encaissement';
import { declarationDeFacture, facturePecActive, facturesPecMock, gardeStatutSeance, pecParId, praticiens, PRATICIEN_UNIQUE, seanceSurFacturePec } from './mock-etat';
import { ok, probleme } from './mock-http';
import { ContexteMock, resumePatient } from './mock-patients';
import { apercuFacturation } from './mock-pec';

// Mock du contrat S6b lot 2 (openapi 0.9.0) : POST /pec/{id}/facture (idempotent), GET /factures-pec/{id}, POST /factures-pec/{id}/avoir, et les gardes
// SEANCE_FACTUREE (sortie d'EFFECTUE), PEC_FACTUREE (réouverture, dans mock-pec) et détachement (dans mock-agenda). Numérotation partagée avec les factures
// de séance (une seule suite par année et par mode, S6b-11). Importé uniquement par le mock. DONNÉES ENTIÈREMENT FICTIVES.

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
let seqFacturePec = 0;
const idFacturePec = (n: number): string => `64000000-0000-4000-8000-${String(n).padStart(12, '0')}`;

interface Champ { field: string; code: string; params: Record<string, unknown> }
const e = (field: string, code: string): Champ => ({ field, code, params: {} });
const lire = (corps: unknown): Record<string, unknown> => (corps && typeof corps === 'object' ? (corps as Record<string, unknown>) : {});
const present = (v: unknown): boolean => v !== undefined && v !== null;
const verrouillee = (cycle: string): boolean => cycle === 'DEPOSEE' || cycle === 'REMBOURSEE';

export function reinitialiserFacturePec(): void {
  facturesPecMock.length = 0;
  seqFacturePec = 0;
}

// Garde du statut de séance (T4) : composée AVANT celle des encaissements (une séance PEC sans créance est aussi protégée par la facture CNAM).
const gardeEncaissement = gardeStatutSeance.verifier;
gardeStatutSeance.verifier = (rdvId) => (seanceSurFacturePec(rdvId) ? 'SEANCE_FACTUREE' : gardeEncaissement(rdvId));

function generer(ctx: ContexteMock, pecId: string): Observable<HttpEvent<unknown>> {
  const pec = UUID.test(pecId) ? pecParId(pecId) : undefined;
  if (!pec || !resumePatient(pec.patientId)) return probleme(404, 'RESSOURCE_INTROUVABLE');
  const b = lire(ctx.req.body);
  const erreurs: Champ[] = [];
  const n = b['nbSeances'];
  const t = b['totalTtcMillimes'];
  if (!present(n)) erreurs.push(e('nbSeances', 'REQUIRED'));
  else if (!Number.isInteger(n) || (n as number) < 1 || (n as number) > 200) erreurs.push(e('nbSeances', 'OUT_OF_RANGE'));
  if (!present(t)) erreurs.push(e('totalTtcMillimes', 'REQUIRED'));
  else if (!Number.isInteger(t) || (t as number) < 1) erreurs.push(e('totalTtcMillimes', 'OUT_OF_RANGE'));
  if (erreurs.length) return probleme(400, 'VALIDATION_ERROR', erreurs);

  const existante = facturePecActive(pec.id);
  if (existante) {
    ctx.auditer('READ_FACTURE', 'FACTURE', pec.patientId);
    return ok(existante); // idempotent : 200, aucun numéro consommé, corps ignoré
  }
  const apercu = apercuFacturation(pec);
  if (apercu.refus) {
    return probleme(409, apercu.refus, undefined, apercu.refus === 'ACCORD_REQUIS' ? { raison: pec.statutAccord } : {});
  }
  if (n !== apercu.seancesFacturables.length || t !== apercu.totalTtcMillimes) return probleme(409, 'LISTE_SEANCES_CHANGEE');

  const params = parametresMock();
  const essai = !params.facturationReelle;
  const aujourdhui = aujourdhuiCabinet(params.fuseau);
  const annee = Number(aujourdhui.slice(0, 4));
  const taux = params.tauxTvaBp ?? 700;
  const { ht, tva } = calculerHt(apercu.totalTtcMillimes, taux);
  const numero = allouer(essai, annee);
  const patient = resumePatient(pec.patientId);
  const resp = praticiens.find((x) => x.id === pec.responsableId) ?? PRATICIEN_UNIQUE;
  const lignes = apercu.seancesFacturables;
  const f: FacturePec = {
    id: idFacturePec(++seqFacturePec), type: 'FACTURE', essai, annee, numero, numeroAffiche: numeroAffiche(essai, numero, annee), statut: 'EMISE',
    dateEmission: aujourdhui, pecId: pec.id, pecCode: apercu.pecCode, patientId: pec.patientId, clientNom: `${patient?.prenom ?? ''} ${patient?.nom ?? ''}`.trim(),
    praticienNom: `${resp.prenom ?? ''} ${resp.nom}`.trim(), base: apercu.base, nbSeances: lignes.length, datePremiereSeance: lignes[0].dateSeance,
    dateDerniereSeance: lignes[lignes.length - 1].dateSeance, tauxTvaBp: taux, totalTtcMillimes: apercu.totalTtcMillimes, totalHtMillimes: ht, totalTvaMillimes: tva,
    lignes: lignes.map((l) => ({ ...l })), emetteurNom: 'Cabinet Démo (fictif)', emetteurIdentifiantFiscal: params.identifiantFiscal ?? null,
    emetteurAdresse: params.adresse ?? null, factureOrigineId: null, factureOrigineNumeroAffiche: null, motifAvoir: null,
  };
  facturesPecMock.push(f);
  ctx.auditer('CREATE_FACTURE', 'FACTURE', pec.patientId);
  return ok(f, 201);
}

function avoir(ctx: ContexteMock, origine: FacturePec): Observable<HttpEvent<unknown>> {
  const motif = lire(ctx.req.body)['motif'];
  if (!present(motif)) return probleme(400, 'VALIDATION_ERROR', [e('motif', 'REQUIRED')]);
  if (!(MOTIFS_AVOIR as readonly unknown[]).includes(motif)) return probleme(400, 'VALIDATION_ERROR', [e('motif', 'INVALID')]);
  if (origine.type !== 'FACTURE' || origine.statut !== 'EMISE') return probleme(409, 'FACTURE_DEJA_ANNULEE');
  const pec = pecParId(origine.pecId);
  if (pec && verrouillee(pec.statutCycle)) return probleme(409, 'PEC_VERROUILLEE');
  // S7a (H7a-8), APRÈS PEC_VERROUILLEE : une facture qui est dans une déclaration ne s'annule pas tant qu'elle n'en est pas retirée.
  const declaree = declarationDeFacture.de(origine.id);
  if (declaree) {
    return probleme(409, 'FACTURE_DECLAREE', undefined, { raison: declaree.statut === 'BROUILLON' ? 'BROUILLON' : 'FIGEE', declarationId: declaree.id, ...(declaree.codeAffiche ? { codeAffiche: declaree.codeAffiche } : {}) });
  }
  const numero = allouer(origine.essai, origine.annee);
  const a: FacturePec = {
    ...origine, id: idFacturePec(++seqFacturePec), type: 'AVOIR', statut: 'EMISE', numero, numeroAffiche: numeroAffiche(origine.essai, numero, origine.annee),
    dateEmission: aujourdhuiCabinet(parametresMock().fuseau), lignes: [], factureOrigineId: origine.id, factureOrigineNumeroAffiche: origine.numeroAffiche,
    motifAvoir: motif as MotifAvoir, totalTtcMillimes: -origine.totalTtcMillimes, totalHtMillimes: -origine.totalHtMillimes, totalTvaMillimes: -origine.totalTvaMillimes,
  };
  origine.statut = 'ANNULEE'; // seul champ qui change sur un document émis : les séances sont libérées (la facture n'est plus ACTIVE)
  facturesPecMock.push(a);
  ctx.auditer('CREATE_AVOIR', 'FACTURE', origine.patientId);
  return ok(a, 201);
}

export function traiterFacturePec(ctx: ContexteMock): Observable<HttpEvent<unknown>> | null {
  const { req, path, moi } = ctx;
  const peut = (perm: string) => moi.permissions.includes(perm as (typeof moi.permissions)[number]);

  const gen = /^\/pec\/([^/]+)\/facture$/.exec(path);
  if (gen) {
    if (req.method !== 'POST') return probleme(405, 'METHODE_NON_SUPPORTEE');
    return peut('FACTURE_PEC_GERER') ? generer(ctx, gen[1]) : probleme(403, 'ACCES_REFUSE');
  }
  const m = /^\/factures-pec\/([^/]+)(\/avoir)?$/.exec(path);
  if (!m) return null;
  if (!peut('FACTURE_PEC_GERER')) return probleme(403, 'ACCES_REFUSE');
  const f = UUID.test(m[1]) ? facturesPecMock.find((x) => x.id === m[1]) : undefined;
  if (!m[2]) {
    if (req.method !== 'GET') return probleme(405, 'METHODE_NON_SUPPORTEE');
    if (!f) return probleme(404, 'RESSOURCE_INTROUVABLE');
    ctx.auditer('READ_FACTURE', 'FACTURE', f.patientId);
    return ok(f);
  }
  if (req.method !== 'POST') return probleme(405, 'METHODE_NON_SUPPORTEE');
  if (!peut('ENCAISSEMENT_ANNULER')) return probleme(403, 'ACCES_REFUSE');
  return f ? avoir(ctx, f) : probleme(404, 'RESSOURCE_INTROUVABLE');
}
