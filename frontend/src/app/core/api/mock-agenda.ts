import { HttpEvent } from '@angular/common/http';
import { Observable } from 'rxjs';
import { ajouterJours, aujourdhuiCabinet, jourDe, jourSemaine, lundiDe, versInstant } from '../i18n/dates-cabinet';
import {
  DUREE_MAX, DUREE_MIN, JOURS_SEMAINE, NOMBRE_MAX, NOMBRE_MIN, Occurrence, ParametresCabinet, PraticienResume, RendezVous, SerieCreee,
  SimulationSerie, StatutRendezVous, STATUTS_RDV,
} from './agenda.models';
import { ok, probleme } from './mock-http';
import { ContexteMock, patientId, resumePatient } from './mock-patients';

// Mock du contrat S3 (openapi v0.5.0, tags agenda et cabinet) pour développer sans back (ng serve --configuration mock).
// Importé uniquement par le mock : absent du build de production. DONNÉES FICTIVES, dates relatives à l'horloge.
// Les règles (durée résolue, conflit par praticien sur [debut, fin), statuts actifs) imitent le serveur POUR LE MOCK.

export const KINE_PRATICIEN_ID = '10000000-0000-4000-8000-000000000001';
export const PRATICIEN_UNIQUE: PraticienResume = { id: KINE_PRATICIEN_ID, nom: 'Démo', prenom: 'Kiné' };

interface RdvMock {
  id: string;
  serieId: string | null;
  patientId: string;
  praticienId: string;
  debut: number;
  fin: number;
  statut: StatutRendezVous;
  version: number;
}

const MIN = 60_000;
const rdvId = (n: number): string => `40000000-0000-4000-8000-${String(n).padStart(12, '0')}`;
const serieIdDe = (n: number): string => `41000000-0000-4000-8000-${String(n).padStart(12, '0')}`;
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const JOUR = /^\d{4}-\d{2}-\d{2}$/;

let parametres: ParametresCabinet = { fuseau: 'Africa/Tunis', dureeSeanceDefautMinutes: 30 };
let praticiens: PraticienResume[] = [PRATICIEN_UNIQUE];
let rdvs: RdvMock[] = [];
let seqRdv = 0;
let seqSerie = 0;

const actif = (s: string): boolean => s === 'PLANIFIE' || s === 'EFFECTUE';

function poser(patient: number, praticienId: string, debut: number, dureeMin: number, statut: StatutRendezVous, serieId: string | null): RdvMock {
  const r: RdvMock = { id: rdvId(++seqRdv), serieId, patientId: patientId(patient), praticienId, debut, fin: debut + dureeMin * MIN, statut, version: 0 };
  rdvs.push(r);
  return r;
}

/** (Ré)initialise l'agenda fictif : séries SA1, SA2, SA4, SA6 et trois rendez-vous isolés (plan S3, section 4, version réduite). */
export function reinitialiserAgenda(maintenant: Date = new Date()): void {
  parametres = { fuseau: 'Africa/Tunis', dureeSeanceDefautMinutes: 30 };
  praticiens = [PRATICIEN_UNIQUE];
  rdvs = [];
  seqRdv = 0;
  seqSerie = 0;
  const tz = parametres.fuseau;
  const lundi = ajouterJours(lundiDe(aujourdhuiCabinet(tz, maintenant)), -7);
  const statutDe = (fin: number): StatutRendezVous => (fin < maintenant.getTime() ? 'EFFECTUE' : 'PLANIFIE');
  const serie = (patient: number, nombre: number, jours: number[], heure: string, duree: number, surcharge: Record<number, number> = {}) => {
    const id = serieIdDe(++seqSerie);
    let n = 0;
    for (let i = 0; n < nombre && i < 120; i++) {
      const jour = ajouterJours(lundi, i);
      if (!jours.includes(jourSemaine(jour))) continue;
      n++;
      const debut = new Date(versInstant(jour, heure, tz)).getTime();
      const d = surcharge[n] ?? duree;
      poser(patient, KINE_PRATICIEN_ID, debut, d, statutDe(debut + d * MIN), id);
    }
  };
  serie(1, 7, [0, 2, 4], '09:00', 30);
  serie(4, 10, [1, 3], '10:00', 45);
  serie(8, 10, [0, 2, 4], '11:00', 30); // patient hors CNAM : série de 10 sans PEC
  serie(7, 6, [0], '14:00', 60, { 4: 90 }); // durée par séance (S3-13)
  const semaine = ajouterJours(lundi, 7);
  poser(15, KINE_PRATICIEN_ID, new Date(versInstant(ajouterJours(semaine, 1), '16:00', tz)).getTime(), 30, 'ABSENT', null);
  poser(16, KINE_PRATICIEN_ID, new Date(versInstant(ajouterJours(semaine, 2), '16:00', tz)).getTime(), 30, 'ANNULE', null);
  poser(20, KINE_PRATICIEN_ID, new Date(versInstant(ajouterJours(semaine, 3), '16:00', tz)).getTime(), 30, 'PLANIFIE', null);
}
reinitialiserAgenda();

/** Pour les tests et la démo « deux praticiens » : remplace la liste des praticiens actifs du cabinet. */
export const definirPraticiensMock = (liste: PraticienResume[]): void => {
  praticiens = liste;
};

const versRdv = (r: RdvMock): RendezVous => ({
  id: r.id, serieId: r.serieId, patient: resumePatient(r.patientId)!, praticien: praticiens.find((p) => p.id === r.praticienId) ?? PRATICIEN_UNIQUE,
  debut: new Date(r.debut).toISOString(), fin: new Date(r.fin).toISOString(), dureeMinutes: Math.round((r.fin - r.debut) / MIN),
  statut: r.statut, version: r.version,
});

const versOccurrence = (debut: number, fin: number, conflit?: boolean): Occurrence => ({
  debut: new Date(debut).toISOString(), fin: new Date(fin).toISOString(), ...(conflit === undefined ? {} : { conflit }),
});

/** Même sémantique que la base (ADR-022) : intervalles semi-ouverts [debut, fin), statuts actifs, même praticien. */
const enConflit = (praticienId: string, debut: number, fin: number, sauf?: string): RdvMock[] =>
  rdvs.filter((r) => r.id !== sauf && r.praticienId === praticienId && actif(r.statut) && r.debut < fin && r.fin > debut);

interface Champ { field: string; code: string; params: Record<string, unknown> }
const e = (field: string, code: string): Champ => ({ field, code, params: {} });

function lire(corps: unknown): Record<string, unknown> {
  return corps && typeof corps === 'object' ? (corps as Record<string, unknown>) : {};
}

const dureeValide = (v: unknown): boolean => Number.isInteger(v) && (v as number) >= DUREE_MIN && (v as number) <= DUREE_MAX;

interface SerieValide { erreurs: Champ[]; praticien?: PraticienResume; duree: number; jours: string[]; nombre: number; dateDebut: string; heure: string; patient: number | null }

function validerSerie(ctx: ContexteMock): SerieValide | { erreur: Observable<HttpEvent<unknown>> } {
  const b = lire(ctx.req.body);
  const erreurs: Champ[] = [];
  const pid = b['patientId'];
  if (typeof pid !== 'string' || !pid) erreurs.push(e('patientId', 'REQUIRED'));
  const nombre = b['nombre'];
  if (typeof nombre !== 'number') erreurs.push(e('nombre', 'REQUIRED'));
  else if (!Number.isInteger(nombre) || nombre < NOMBRE_MIN || nombre > NOMBRE_MAX) erreurs.push(e('nombre', 'OUT_OF_RANGE'));
  const jours = Array.isArray(b['joursSemaine']) ? [...new Set(b['joursSemaine'] as string[])] : [];
  if (!jours.length) erreurs.push(e('joursSemaine', 'REQUIRED'));
  else if (jours.some((j) => !(JOURS_SEMAINE as readonly string[]).includes(j))) erreurs.push(e('joursSemaine', 'INVALID'));
  const heure = b['heureDebut'];
  if (typeof heure !== 'string' || !heure) erreurs.push(e('heureDebut', 'REQUIRED'));
  else if (!/^([01]\d|2[0-3]):[0-5]\d$/.test(heure)) erreurs.push(e('heureDebut', 'INVALID_FORMAT'));
  const dateDebut = b['dateDebut'];
  if (typeof dateDebut !== 'string' || !dateDebut) erreurs.push(e('dateDebut', 'REQUIRED'));
  else if (!JOUR.test(dateDebut)) erreurs.push(e('dateDebut', 'INVALID_FORMAT'));
  const d = b['dureeMinutes'];
  if (d !== undefined && d !== null && !dureeValide(d)) erreurs.push(e('dureeMinutes', 'OUT_OF_RANGE'));
  let praticien: PraticienResume | undefined;
  const prid = b['praticienId'];
  if (prid !== undefined && prid !== null) {
    praticien = typeof prid === 'string' ? praticiens.find((p) => p.id === prid) : undefined;
    if (!praticien) erreurs.push(e('praticienId', 'PRATICIEN_INVALIDE'));
  } else if (praticiens.length === 1) praticien = praticiens[0];
  else if (praticiens.length > 1) {
    praticien = praticiens.find((p) => p.id === ctx.moi.id);
    if (!praticien) erreurs.push(e('praticienId', 'REQUIRED'));
  } else erreurs.push(e('praticienId', 'PRATICIEN_INVALIDE'));
  if (erreurs.length) return { erreur: probleme(400, 'VALIDATION_ERROR', erreurs) };
  if (typeof pid !== 'string' || !UUID.test(pid) || !resumePatient(pid)) return { erreur: probleme(404, 'RESSOURCE_INTROUVABLE') };
  const duree = d === undefined || d === null ? parametres.dureeSeanceDefautMinutes : (d as number);
  return {
    erreurs, praticien, duree, jours, nombre: nombre as number, dateDebut: dateDebut as string, heure: heure as string,
    patient: Number(pid.slice(-12)),
  };
}

function generer(v: SerieValide): { debut: number; fin: number }[] {
  const out: { debut: number; fin: number }[] = [];
  const indices = v.jours.map((j) => (JOURS_SEMAINE as readonly string[]).indexOf(j));
  for (let i = 0; out.length < v.nombre && i < 730; i++) {
    const jour = ajouterJours(v.dateDebut, i);
    if (!indices.includes(jourSemaine(jour))) continue;
    const debut = new Date(versInstant(jour, v.heure, parametres.fuseau)).getTime();
    out.push({ debut, fin: debut + v.duree * MIN });
  }
  return out;
}

export function traiterAgenda(ctx: ContexteMock): Observable<HttpEvent<unknown>> | null {
  const { req, path, moi } = ctx;
  const peut = (perm: string) => moi.permissions.includes(perm as (typeof moi.permissions)[number]);

  if (path === '/praticiens' && req.method === 'GET') {
    return peut('AGENDA_LIRE') ? ok([...praticiens].sort((a, b) => a.nom.localeCompare(b.nom))) : probleme(403, 'ACCES_REFUSE');
  }
  if (path === '/cabinet/parametres') {
    if (req.method === 'GET') return peut('AGENDA_LIRE') ? ok({ ...parametres }) : probleme(403, 'ACCES_REFUSE');
    if (req.method === 'PATCH') {
      if (!peut('CABINET_PARAMETRER')) return probleme(403, 'ACCES_REFUSE');
      const d = lire(req.body)['dureeSeanceDefautMinutes'];
      if (d !== undefined && d !== null && !dureeValide(d)) return probleme(400, 'VALIDATION_ERROR', [e('dureeSeanceDefautMinutes', 'OUT_OF_RANGE')]);
      if (d !== undefined && d !== null) parametres = { ...parametres, dureeSeanceDefautMinutes: d as number };
      return ok({ ...parametres });
    }
    return null;
  }
  if (path === '/series/simulation' && req.method === 'POST') {
    if (!peut('AGENDA_ECRIRE')) return probleme(403, 'ACCES_REFUSE');
    const v = validerSerie(ctx);
    if ('erreur' in v) return v.erreur;
    const occ = generer(v).map((o) => versOccurrence(o.debut, o.fin, enConflit(v.praticien!.id, o.debut, o.fin).length > 0));
    const corps: SimulationSerie = {
      praticien: v.praticien, dureeMinutes: v.duree, occurrences: occ, nombreConflits: occ.filter((o) => o.conflit).length,
    };
    return ok(corps);
  }
  if (path === '/series' && req.method === 'POST') {
    if (!peut('AGENDA_ECRIRE')) return probleme(403, 'ACCES_REFUSE');
    const v = validerSerie(ctx);
    if ('erreur' in v) return v.erreur;
    const sur = lire(req.body)['surConflit'] ?? 'REFUSER';
    if (sur !== 'REFUSER' && sur !== 'SAUTER') return probleme(400, 'VALIDATION_ERROR', [e('surConflit', 'INVALID')]);
    const toutes = generer(v);
    const conflits = toutes.filter((o) => enConflit(v.praticien!.id, o.debut, o.fin).length > 0);
    if (conflits.length && sur === 'REFUSER') {
      return probleme(409, 'CRENEAU_OCCUPE', undefined, { conflits: conflits.map((o) => versOccurrence(o.debut, o.fin, true)) });
    }
    const id = serieIdDe(++seqSerie + 100);
    const crees = toutes.filter((o) => !conflits.includes(o)).map((o) => poser(v.patient!, v.praticien!.id, o.debut, v.duree, 'PLANIFIE', id));
    ctx.auditer('CREATE_SERIE', 'SERIE', patientId(v.patient!));
    const corps: SerieCreee = {
      serieId: id, dureeMinutes: v.duree, rendezVous: crees.map(versRdv), datesSautees: conflits.map((o) => versOccurrence(o.debut, o.fin, true)),
    };
    return ok(corps, 201);
  }
  if (path === '/rendez-vous' && req.method === 'GET') {
    if (!peut('AGENDA_LIRE')) return probleme(403, 'ACCES_REFUSE');
    const q = req.params;
    const from = q.get('from'), to = q.get('to');
    const erreurs: Champ[] = [];
    if (!from) erreurs.push(e('from', 'REQUIRED'));
    else if (!JOUR.test(from)) erreurs.push(e('from', 'INVALID_FORMAT'));
    if (!to) erreurs.push(e('to', 'REQUIRED'));
    else if (!JOUR.test(to)) erreurs.push(e('to', 'INVALID_FORMAT'));
    const pid = q.get('praticienId');
    if (pid && !UUID.test(pid)) erreurs.push(e('praticienId', 'INVALID_FORMAT'));
    if (!erreurs.length && (from! > to! || Date.parse(to!) - Date.parse(from!) > 31 * 86_400_000)) erreurs.push(e('to', 'OUT_OF_RANGE'));
    if (erreurs.length) return probleme(400, 'VALIDATION_ERROR', erreurs);
    const inactifs = q.get('inclureInactifs') !== 'false';
    const liste = rdvs
      .filter((r) => {
        const jour = jourDe(new Date(r.debut), parametres.fuseau);
        return jour >= from! && jour <= to! && (!pid || r.praticienId === pid) && (inactifs || actif(r.statut))
          && (!q.get('patientId') || r.patientId === q.get('patientId'));
      })
      .sort((a, b) => a.debut - b.debut)
      .map(versRdv);
    ctx.auditer('LIST_RDV', 'RENDEZ_VOUS', null);
    return ok(liste);
  }
  const m = /^\/rendez-vous\/([^/]+)(\/statut)?$/.exec(path);
  if (!m) return null;
  if (!peut('AGENDA_ECRIRE')) return probleme(403, 'ACCES_REFUSE');
  const r = UUID.test(m[1]) ? rdvs.find((x) => x.id === m[1]) : undefined;
  if (!r) return probleme(404, 'RESSOURCE_INTROUVABLE');
  const b = lire(req.body);
  if (typeof b['version'] !== 'number') return probleme(400, 'VALIDATION_ERROR', [e('version', 'REQUIRED')]);
  const refuserConflit = (praticienId: string, debut: number, fin: number): Observable<HttpEvent<unknown>> | null => {
    const c = enConflit(praticienId, debut, fin, r.id);
    return c.length ? probleme(409, 'CRENEAU_OCCUPE', undefined, { conflits: c.map((x) => versOccurrence(x.debut, x.fin, true)) }) : null;
  };
  if (m[2] && req.method === 'PUT') {
    const statut = b['statut'];
    if (!(STATUTS_RDV as readonly unknown[]).includes(statut)) return probleme(400, 'VALIDATION_ERROR', [e('statut', 'INVALID')]);
    if (b['version'] !== r.version) return probleme(409, 'VERSION_CONFLICT');
    if (actif(statut as string) && !actif(r.statut)) {
      const refus = refuserConflit(r.praticienId, r.debut, r.fin);
      if (refus) return refus;
    }
    r.statut = statut as StatutRendezVous;
    r.version += 1;
    ctx.auditer('UPDATE_RDV', 'RENDEZ_VOUS', r.patientId);
    return ok(versRdv(r));
  }
  if (!m[2] && req.method === 'PATCH') {
    const { debut, dureeMinutes, praticienId } = b;
    const present = (v: unknown) => v !== undefined && v !== null;
    if (!present(debut) && !present(dureeMinutes) && !present(praticienId)) return probleme(400, 'VALIDATION_ERROR', [e('corps', 'REQUIRED')]);
    const erreurs: Champ[] = [];
    if (present(dureeMinutes) && !dureeValide(dureeMinutes)) erreurs.push(e('dureeMinutes', 'OUT_OF_RANGE'));
    if (present(debut) && (typeof debut !== 'string' || Number.isNaN(Date.parse(debut)))) erreurs.push(e('debut', 'INVALID_FORMAT'));
    if (present(praticienId) && !praticiens.some((p) => p.id === praticienId)) erreurs.push(e('praticienId', 'PRATICIEN_INVALIDE'));
    if (erreurs.length) return probleme(400, 'VALIDATION_ERROR', erreurs);
    if (b['version'] !== r.version) return probleme(409, 'VERSION_CONFLICT');
    const nouveauDebut = present(debut) ? Date.parse(debut as string) : r.debut;
    const duree = present(dureeMinutes) ? (dureeMinutes as number) * MIN : r.fin - r.debut;
    const cible = present(praticienId) ? (praticienId as string) : r.praticienId;
    if (actif(r.statut)) {
      const refus = refuserConflit(cible, nouveauDebut, nouveauDebut + duree);
      if (refus) return refus;
    }
    r.debut = nouveauDebut;
    r.fin = nouveauDebut + duree;
    r.praticienId = cible;
    r.version += 1;
    ctx.auditer('UPDATE_RDV', 'RENDEZ_VOUS', r.patientId);
    return ok(versRdv(r));
  }
  return null;
}
