import { HttpEvent, HttpRequest } from '@angular/common/http';
import { Observable } from 'rxjs';
import { ok, probleme } from './mock-http';
import { AuditAction, Moi } from './models';
import {
  ChampEnDoublon, ChampManquant, Consentement, PagePatientResume, Patient, PatientEcriture, PatientResume, TYPES_ASSURE, TYPES_PIECE,
} from './patient.models';

// Mock du contrat S2 (openapi v0.5.0) pour développer sans back (ng serve --configuration mock).
// Importé uniquement par le mock : absent du build de production. DONNÉES ENTIÈREMENT FICTIVES : noms inventés, numéros de pièce
// et d'affiliation manifestement faux (00000001, 99000001...), téléphones 00 000 xxx. Déterministe (aucun aléa).
// Les règles ci-dessous (complétude, doublon, validation) imitent le serveur POUR LE MOCK ; le front ne les recode pas.

export const patientId = (n: number): string => `30000000-0000-4000-8000-${String(n).padStart(12, '0')}`;

interface PatientMock extends PatientEcriture {
  id: string;
  version: number;
  archive: boolean;
  createdAt: string;
  consentements: Consentement[];
}

const KINE_ID = '10000000-0000-4000-8000-000000000001';

/** Les 20 patients de la démo (plan S2, section 6) ; P19 est archivé (absent des recherches). */
export function creerPatientsMock(): PatientMock[] {
  type Assurance = 'HORS' | 'PRINCIPAL' | 'AYANT_DROIT';
  type Clinique = 'OUI' | 'PATHOLOGIE' | 'AUCUN';
  type Consent = 'DONNE' | 'NON' | 'RETIRE';
  const defs: [number, string, string, Assurance, number | null, 'CIN' | 'PASSEPORT' | null, Clinique, Consent, { archive?: boolean; sansNaissance?: boolean }?][] = [
    [1, 'Fictif', 'Amel', 'PRINCIPAL', 1, 'CIN', 'OUI', 'DONNE'],
    [2, 'Fictif', 'Karim', 'AYANT_DROIT', 1, 'CIN', 'OUI', 'DONNE'],
    [3, 'Fictif', 'Nour', 'AYANT_DROIT', 1, null, 'PATHOLOGIE', 'NON'],
    [4, 'Imaginaire', 'Sami', 'PRINCIPAL', 4, 'CIN', 'OUI', 'DONNE'],
    [5, 'Imaginaire', 'Leila', 'PRINCIPAL', 5, 'CIN', 'OUI', 'DONNE'],
    [6, 'Inventé', 'Walid', 'PRINCIPAL', 6, 'PASSEPORT', 'OUI', 'DONNE'],
    [7, 'Inventée', 'Hana', 'PRINCIPAL', 7, 'CIN', 'OUI', 'DONNE'],
    [8, 'Ben Salah', 'Exemple', 'HORS', null, 'CIN', 'OUI', 'DONNE'],
    [9, 'Simulé', 'Mariem', 'HORS', null, 'CIN', 'PATHOLOGIE', 'DONNE'],
    [10, 'Simulé', 'Tarek', 'HORS', null, 'PASSEPORT', 'OUI', 'NON'],
    [11, 'Témoin', 'Salma', 'HORS', null, null, 'PATHOLOGIE', 'DONNE'],
    [12, 'Témoin', 'Bilel', 'PRINCIPAL', 12, 'CIN', 'AUCUN', 'DONNE'],
    [13, 'Modèle', 'Ines', 'HORS', null, null, 'AUCUN', 'DONNE'],
    [14, 'Modèle', 'Fares', 'PRINCIPAL', 14, 'CIN', 'OUI', 'RETIRE'],
    [15, 'Bouazza', 'Hédi', 'HORS', null, 'CIN', 'OUI', 'DONNE'],
    [16, 'تجريبي', 'سلمى', 'HORS', null, 'CIN', 'OUI', 'DONNE'],
    [17, 'Anonyme', 'Moez', 'PRINCIPAL', 17, 'CIN', 'OUI', 'DONNE'],
    [18, 'Anonyme', 'Dorra', 'PRINCIPAL', 18, 'CIN', 'OUI', 'DONNE'],
    [19, 'Fictif', 'Rafik', 'PRINCIPAL', 19, 'CIN', 'OUI', 'DONNE', { archive: true }],
    [20, 'Fictif', 'Sarra', 'HORS', null, 'CIN', 'OUI', 'DONNE', { sansNaissance: true }],
  ];
  const deux = (n: number) => String(n).padStart(2, '0');
  return defs.map(([n, nom, prenom, assurance, aff, piece, clinique, consent, opt]) => {
    const recueilliLe = `2026-10-${deux(1 + (n % 28))}T09:${deux(n)}:00.000Z`;
    const consentements: Consentement[] =
      consent === 'NON'
        ? []
        : [{
            id: `31000000-0000-4000-8000-${String(n).padStart(12, '0')}`, versionTexte: '2026-11-BROUILLON', recueilliLe,
            recueilliParId: KINE_ID, recueilliParNom: 'Kiné Démo', retireLe: consent === 'RETIRE' ? `2026-11-0${1 + (n % 9)}T10:00:00.000Z` : null,
          }];
    return {
      id: patientId(n), nom, prenom,
      dateNaissance: opt?.sansNaissance ? null : `${1950 + n}-${deux(1 + (n % 12))}-${deux(1 + ((n * 3) % 28))}`,
      telephone: `00 000 ${100 + n}`,
      adresse: n % 2 === 0 ? `${n} rue Imaginaire, Ville Fictive` : null,
      typePiece: piece, numeroPiece: piece === 'CIN' ? String(n).padStart(8, '0') : piece === 'PASSEPORT' ? `XX${String(n).padStart(6, '0')}` : null,
      numeroAffiliation: aff === null ? null : `99${String(aff).padStart(6, '0')}`,
      typeAssure: assurance === 'HORS' ? null : assurance === 'AYANT_DROIT' ? 'AYANT_DROIT' : 'ASSURE_PRINCIPAL',
      medecinPrescripteur: clinique === 'OUI' ? 'Dr Imaginaire' : null,
      pathologie: clinique === 'AUCUN' ? null : 'lombalgie (exemple)',
      version: 0, archive: !!opt?.archive, createdAt: `2026-10-${deux(1 + (n % 28))}T08:00:00.000Z`, consentements,
    } as PatientMock;
  });
}

let patients: PatientMock[] = creerPatientsMock();
let seqConsentement = 0;

export const reinitialiserPatients = (): void => {
  patients = creerPatientsMock();
  seqConsentement = 0;
};

/** Nombre de patients non archivés (checklist « premiers pas », S-UI-4a). */
export const nombrePatientsMock = (): number => patients.filter((p) => !p.archive).length;

/** Cabinet vide (démonstration d'un NOUVEAU cabinet, S-UI-4a) : aucun patient. */
export const viderPatients = (): void => {
  patients = [];
};

/** Nom résolu à la LECTURE du journal (jamais stocké) ; null si le patient est introuvable ou archivé (« patient indisponible »). */
export const libellePatient = (id: string): string | null => {
  const p = patients.find((x) => x.id === id && !x.archive);
  return p ? `${p.nom} ${p.prenom}` : null;
};

/** Résumé d'un patient non archivé (utilisé par le mock de l'agenda) ; null si introuvable. */
export const resumePatient = (id: string): PatientResume | null => {
  const p = patients.find((x) => x.id === id && !x.archive);
  return p ? versResume(p) : null;
};

/** Données de la fiche utiles à la pré-saisie d'une PEC (affiliation par défaut et type d'assuré) ; null si introuvable ou archivé. */
export const donneesPourPec = (id: string): { resume: PatientResume; numeroAffiliation: string | null; typeAssure: Patient['typeAssure'] } | null => {
  const p = patients.find((x) => x.id === id && !x.archive);
  return p ? { resume: versResume(p), numeroAffiliation: p.numeroAffiliation, typeAssure: p.typeAssure } : null;
};

// --- Règles du mock ---------------------------------------------------------------------------------------------

const courant = (p: PatientMock): Consentement | undefined => p.consentements.find((c) => !c.retireLe);
const normPiece = (s: string): string => s.replace(/[^0-9A-Za-z]/g, '').toUpperCase();
/** Recherche insensible à la casse et aux accents (comme ADR-015) ; marques arabes retirées. */
const normRecherche = (s: string): string =>
  s.normalize('NFD').replace(/[̀-ًͯ-ٟـ]/g, '').toLowerCase().replace(/\s+/g, ' ').trim();
const chiffres = (s: string): string => s.replace(/\D/g, '');

/** Politique provisoire du CEO (côté back) : pièce et prescripteur/pathologie manquants signalés, jamais l'affiliation. */
const champsManquants = (p: PatientMock): ChampManquant[] => {
  const m: ChampManquant[] = [];
  if (!p.typePiece || !p.numeroPiece) m.push('PIECE_IDENTITE');
  if (!p.medecinPrescripteur && !p.pathologie) m.push('PRESCRIPTEUR_OU_PATHOLOGIE');
  return m;
};

const versResume = (p: PatientMock): PatientResume => ({
  id: p.id, nom: p.nom, prenom: p.prenom, telephone: p.telephone, dateNaissance: p.dateNaissance,
  consentementRecueilli: !!courant(p), champsManquants: champsManquants(p),
});

const versDetail = (p: PatientMock): Patient => ({
  ...versResume(p),
  nom: p.nom, prenom: p.prenom, dateNaissance: p.dateNaissance, telephone: p.telephone, adresse: p.adresse, typePiece: p.typePiece,
  numeroPiece: p.numeroPiece, numeroAffiliation: p.numeroAffiliation, typeAssure: p.typeAssure, pathologie: p.pathologie,
  medecinPrescripteur: p.medecinPrescripteur, version: p.version, createdAt: p.createdAt,
  consentement: p.consentements.length ? { ...p.consentements[p.consentements.length - 1] } : null,
});

interface ErreurChamp { field: string; code: string }

const aujourdhui = (): string => {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
};

/** Valide le corps (400 par champ). Renvoie les erreurs et l'écriture nettoyée. */
function valider(corps: unknown): { erreurs: ErreurChamp[]; v: PatientEcriture } {
  const b = (corps && typeof corps === 'object' ? corps : {}) as Record<string, unknown>;
  const s = (k: string): string | null => (typeof b[k] === 'string' && (b[k] as string).trim() !== '' ? (b[k] as string).trim() : null);
  const erreurs: ErreurChamp[] = [];
  const requis = (k: string, max: number) => {
    const v = s(k);
    if (!v) erreurs.push({ field: k, code: 'REQUIRED' });
    else if (v.length > max) erreurs.push({ field: k, code: 'INVALID_LENGTH' });
    return v ?? '';
  };
  const facultatif = (k: string, max: number) => {
    const v = s(k);
    if (v && v.length > max) erreurs.push({ field: k, code: 'INVALID_LENGTH' });
    return v;
  };
  const nom = requis('nom', 100);
  const prenom = requis('prenom', 100);
  const telephone = requis('telephone', 30);
  if (telephone && !/^[0-9 +().-]{6,30}$/.test(telephone)) erreurs.push({ field: 'telephone', code: 'INVALID_FORMAT' });
  const dateNaissance = s('dateNaissance');
  if (dateNaissance) {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(dateNaissance)) erreurs.push({ field: 'dateNaissance', code: 'INVALID_FORMAT' });
    else if (dateNaissance > aujourdhui()) erreurs.push({ field: 'dateNaissance', code: 'DATE_FUTURE' });
  }
  const adresse = facultatif('adresse', 300);
  const typePiece = s('typePiece') as PatientEcriture['typePiece'];
  if (typePiece && !TYPES_PIECE.includes(typePiece)) erreurs.push({ field: 'typePiece', code: 'INVALID' });
  const numeroPiece = s('numeroPiece');
  if (numeroPiece) {
    const n = normPiece(numeroPiece);
    if (n.length < 5 || n.length > 20) erreurs.push({ field: 'numeroPiece', code: 'INVALID_LENGTH' });
  }
  if (typePiece && !numeroPiece) erreurs.push({ field: 'numeroPiece', code: 'REQUIRED' });
  if (numeroPiece && !typePiece) erreurs.push({ field: 'typePiece', code: 'REQUIRED' });
  const numeroAffiliation = facultatif('numeroAffiliation', 30);
  const typeAssure = s('typeAssure') as PatientEcriture['typeAssure'];
  if (typeAssure && !TYPES_ASSURE.includes(typeAssure)) erreurs.push({ field: 'typeAssure', code: 'INVALID' });
  const pathologie = facultatif('pathologie', 500);
  const medecinPrescripteur = facultatif('medecinPrescripteur', 200);
  return {
    erreurs,
    v: { nom, prenom, dateNaissance, telephone, adresse, typePiece, numeroPiece, numeroAffiliation, typeAssure, pathologie, medecinPrescripteur },
  };
}

/** Doublon (plan S2 2.3) : pièce même type ; affiliation seulement entre assurés principaux (type nul = principal). */
function doublons(c: PatientEcriture, soi?: string): { champs: ChampEnDoublon[]; existants: PatientMock[] } {
  const champs = new Set<ChampEnDoublon>();
  const existants: PatientMock[] = [];
  for (const e of patients) {
    if (e.archive || e.id === soi) continue;
    let doublon = false;
    if (c.typePiece && c.numeroPiece && e.typePiece === c.typePiece && e.numeroPiece && normPiece(e.numeroPiece) === normPiece(c.numeroPiece)) {
      champs.add('PIECE');
      doublon = true;
    }
    if (c.numeroAffiliation && c.typeAssure !== 'AYANT_DROIT' && e.numeroAffiliation && e.typeAssure !== 'AYANT_DROIT'
      && normPiece(e.numeroAffiliation) === normPiece(c.numeroAffiliation)) {
      champs.add('AFFILIATION');
      doublon = true;
    }
    if (doublon) existants.push(e);
  }
  return { champs: (['PIECE', 'AFFILIATION'] as ChampEnDoublon[]).filter((x) => champs.has(x)), existants };
}

export interface ContexteMock {
  req: HttpRequest<unknown>;
  /** Chemin sous /api/v1 (sans query). */
  path: string;
  moi: Moi;
  auditer: (action: AuditAction, type: string | null, patientId: string | null) => void;
}

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/** Traite /patients... ; renvoie null si le chemin n'est pas du ressort de S2. */
export function traiterPatients(ctx: ContexteMock): Observable<HttpEvent<unknown>> | null {
  const { req, path, moi } = ctx;
  if (!path.startsWith('/patients')) return null;
  if (/^\/patients\/[^/]+\/solde$/.test(path)) return null;
  const peut = (perm: string) => moi.permissions.includes(perm as Moi['permissions'][number]);

  if (path === '/patients' && req.method === 'GET') {
    if (!peut('PATIENT_LIRE')) return probleme(403, 'ACCES_REFUSE');
    return rechercher(ctx);
  }
  if (path === '/patients' && req.method === 'POST') {
    if (!peut('PATIENT_ECRIRE')) return probleme(403, 'ACCES_REFUSE');
    return creer(ctx);
  }
  const m = /^\/patients\/([^/]+)(\/consentements(?:\/courant)?)?$/.exec(path);
  if (!m) return null;
  const [, id, sous] = m;
  const p = UUID.test(id) ? patients.find((x) => x.id === id && !x.archive) : undefined;

  if (!sous && req.method === 'GET') {
    if (!peut('PATIENT_LIRE')) return probleme(403, 'ACCES_REFUSE');
    if (!p) return probleme(404, 'RESSOURCE_INTROUVABLE');
    ctx.auditer('READ_PATIENT', 'PATIENT', p.id);
    return ok(versDetail(p));
  }
  if (!sous && req.method === 'PUT') {
    if (!peut('PATIENT_ECRIRE')) return probleme(403, 'ACCES_REFUSE');
    if (!p) return probleme(404, 'RESSOURCE_INTROUVABLE');
    return modifier(ctx, p);
  }
  if (sous === '/consentements' && req.method === 'POST') {
    if (!peut('CONSENTEMENT_ECRIRE')) return probleme(403, 'ACCES_REFUSE');
    if (!p) return probleme(404, 'RESSOURCE_INTROUVABLE');
    const vt = (req.body as { versionTexte?: unknown } | null)?.versionTexte;
    if (typeof vt !== 'string' || !vt.trim()) return probleme(400, 'VALIDATION_ERROR', [{ field: 'versionTexte', code: 'REQUIRED', params: {} }]);
    if (vt.length > 40) return probleme(400, 'VALIDATION_ERROR', [{ field: 'versionTexte', code: 'INVALID_LENGTH', params: {} }]);
    if (courant(p)) return probleme(409, 'CONSENTEMENT_DEJA_ACTIF');
    const c: Consentement = {
      id: `31100000-0000-4000-8000-${String(++seqConsentement).padStart(12, '0')}`, versionTexte: vt.trim(), recueilliLe: new Date().toISOString(),
      recueilliParId: moi.id, recueilliParNom: `${moi.prenom ?? ''} ${moi.nom}`.trim(), retireLe: null,
    };
    p.consentements.push(c);
    ctx.auditer('CREATE_CONSENTEMENT', 'CONSENTEMENT', p.id);
    return ok({ ...c }, 201);
  }
  if (sous === '/consentements/courant' && req.method === 'DELETE') {
    if (!peut('CONSENTEMENT_ECRIRE')) return probleme(403, 'ACCES_REFUSE');
    const c = p && courant(p);
    if (!p || !c) return probleme(404, 'RESSOURCE_INTROUVABLE');
    c.retireLe = new Date().toISOString();
    ctx.auditer('UPDATE_CONSENTEMENT', 'CONSENTEMENT', p.id);
    return ok(null, 204);
  }
  return null;
}

function rechercher({ req, auditer }: ContexteMock): Observable<HttpEvent<unknown>> {
  const q = req.params;
  const page = Number(q.get('page') ?? 0);
  const size = Number(q.get('size') ?? 20);
  const erreurs: ErreurChamp[] = [];
  if (!Number.isInteger(page) || page < 0) erreurs.push({ field: 'page', code: 'OUT_OF_RANGE' });
  if (!Number.isInteger(size) || size < 1 || size > 100) erreurs.push({ field: 'size', code: 'OUT_OF_RANGE' });
  const terme = q.get('q') ?? '';
  if (terme.length > 100) erreurs.push({ field: 'q', code: 'INVALID_LENGTH' });
  const typePiece = q.get('typePiece');
  if (typePiece && !TYPES_PIECE.includes(typePiece as 'CIN')) erreurs.push({ field: 'typePiece', code: 'INVALID_FORMAT' });
  if (erreurs.length) return probleme(400, 'VALIDATION_ERROR', erreurs.map((e) => ({ ...e, params: {} })));

  let l = patients.filter((p) => !p.archive);
  const mots = normRecherche(terme).split(' ').filter(Boolean);
  if (mots.length) {
    l = l.filter((p) => {
      const cible = `${normRecherche(`${p.nom} ${p.prenom}`)} ${chiffres(p.telephone)}`;
      return mots.every((w) => cible.includes(w));
    });
  }
  const numeroPiece = q.get('numeroPiece');
  if (numeroPiece) {
    l = l.filter((p) => !!p.numeroPiece && normPiece(p.numeroPiece) === normPiece(numeroPiece) && (!typePiece || p.typePiece === typePiece));
  }
  const aff = q.get('numeroAffiliation');
  if (aff) l = l.filter((p) => !!p.numeroAffiliation && normPiece(p.numeroAffiliation) === normPiece(aff));
  l = [...l].sort((a, b) => normRecherche(`${a.nom} ${a.prenom}`).localeCompare(normRecherche(`${b.nom} ${b.prenom}`)));
  const total = l.length;
  auditer('SEARCH_PATIENT', 'PATIENT', null);
  const corps: PagePatientResume = { content: l.slice(page * size, (page + 1) * size).map(versResume), page, size, totalElements: total };
  return ok(corps);
}

function creer({ req, auditer }: ContexteMock): Observable<HttpEvent<unknown>> {
  const { erreurs, v } = valider(req.body);
  if (erreurs.length) return probleme(400, 'VALIDATION_ERROR', erreurs.map((e) => ({ ...e, params: {} })));
  if (req.params.get('confirmerDoublon') !== 'true') {
    const d = doublons(v);
    if (d.champs.length) {
      return probleme(409, 'DOUBLON_PATIENT', undefined, { patientsExistants: d.existants.map(versResume), champsEnDoublon: d.champs });
    }
  }
  const n = patients.length + 1;
  const p: PatientMock = { ...v, id: patientId(n), version: 0, archive: false, createdAt: new Date().toISOString(), consentements: [] };
  patients.push(p);
  auditer('CREATE_PATIENT', 'PATIENT', p.id);
  return ok(versDetail(p), 201);
}

function modifier({ req, auditer }: ContexteMock, p: PatientMock): Observable<HttpEvent<unknown>> {
  const { erreurs, v } = valider(req.body);
  const version = (req.body as { version?: unknown } | null)?.version;
  if (typeof version !== 'number') erreurs.push({ field: 'version', code: 'REQUIRED' });
  if (erreurs.length) return probleme(400, 'VALIDATION_ERROR', erreurs.map((e) => ({ ...e, params: {} })));
  if (version !== p.version) return probleme(409, 'VERSION_CONFLICT');
  const change = v.typePiece !== p.typePiece || v.numeroPiece !== p.numeroPiece
    || v.numeroAffiliation !== p.numeroAffiliation || v.typeAssure !== p.typeAssure;
  if (change && req.params.get('confirmerDoublon') !== 'true') {
    const d = doublons(v, p.id);
    if (d.champs.length) {
      return probleme(409, 'DOUBLON_PATIENT', undefined, { patientsExistants: d.existants.map(versResume), champsEnDoublon: d.champs });
    }
  }
  Object.assign(p, v);
  p.version += 1;
  auditer('UPDATE_PATIENT', 'PATIENT', p.id);
  return ok(versDetail(p));
}
