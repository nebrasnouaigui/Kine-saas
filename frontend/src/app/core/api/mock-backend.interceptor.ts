import { HttpInterceptorFn } from '@angular/common/http';
import { reinitialiserAgenda, traiterAgenda } from './mock-agenda';
import { CABINET_ID, CompteMock, creerDonneesMock } from './mock-data';
import { ok, probleme } from './mock-http';
import { reinitialiserDeclaration, semerFacturesReellesMock, traiterDeclaration } from './mock-declaration';
import { reinitialiserEncaissement, traiterEncaissement } from './mock-encaissement';
import { reinitialiserFacturePec, traiterFacturePec } from './mock-facture-pec';
import { reinitialiserPec, traiterPec } from './mock-pec';
import { reinitialiserPremiersPas, traiterPremiersPas, viderCabinetMock } from './mock-premiers-pas';
import { libellePatient, reinitialiserPatients, traiterPatients } from './mock-patients';
import { AuditLog, ConfigPublique, Moi, Permission, Utilisateur } from './models';

// Mock du contrat S1 pour développer sans back (ng serve --configuration mock). Données fictives uniquement (mock-data.ts).
const PERMISSIONS_KINE: Permission[] = ['UTILISATEUR_GERER', 'AUDIT_LIRE', 'PATIENT_LIRE', 'PATIENT_ECRIRE', 'CONSENTEMENT_ECRIRE', 'AGENDA_LIRE', 'AGENDA_ECRIRE', 'CABINET_PARAMETRER', 'PRISE_EN_CHARGE_LIRE', 'PRISE_EN_CHARGE_ECRIRE', 'ENCAISSER', 'ENCAISSEMENT_ANNULER', 'FACTURE_PEC_GERER', 'MEMOIRE_SEANCES_LIRE', 'DECLARATION_GERER'];
const PERMISSIONS_SECRETAIRE: Permission[] = ['PATIENT_LIRE', 'PATIENT_ECRIRE', 'CONSENTEMENT_ECRIRE', 'AGENDA_LIRE', 'AGENDA_ECRIRE', 'PRISE_EN_CHARGE_LIRE', 'ENCAISSER'];

let comptes: CompteMock[] = [];
let journal: AuditLog[] = [];
let courant: Moi | null = null;
let echecs = 0;
let utilisateurs: Utilisateur[] = [];

/** (Ré)initialise l'état du mock ; appelé au chargement et par les tests. */
export const reinitialiserMock = (maintenant: Date = new Date(), options: { vide?: boolean; reel?: boolean } = {}) => {
  const d = creerDonneesMock(maintenant);
  comptes = d.comptes; journal = d.journal; utilisateurs = d.comptes.map((c) => c.utilisateur);
  courant = null; echecs = 0;
  reinitialiserPatients();
  reinitialiserAgenda(maintenant);
  reinitialiserPec(maintenant);
  reinitialiserEncaissement();
  reinitialiserFacturePec();
  reinitialiserDeclaration();
  reinitialiserPremiersPas();
  if (options.vide) viderCabinetMock();
  if (options.reel) semerFacturesReellesMock();
};
/** Ouvrir l'application avec `?mock=vide` démarre sur un NOUVEAU cabinet vide (onboarding, états vides). Lu une fois au chargement ; jamais dans le build de production (mock seulement). */
const demarrerAvec = (mode: string): boolean => typeof location !== 'undefined' && new URLSearchParams(location.search).get('mock') === mode;
/** `?mock=reel` (S7a) : cabinet en facturation RÉELLE avec quelques factures CNAM à déclarer (le cabinet de démonstration est en mode essai : rien à déclarer). */
reinitialiserMock(new Date(), { vide: demarrerAvec('vide'), reel: demarrerAvec('reel') });

const versMoi = (c: CompteMock): Moi => ({
  id: c.utilisateur.id, email: c.utilisateur.email, nom: c.utilisateur.nom, prenom: c.utilisateur.prenom,
  role: c.utilisateur.role, cabinetId: CABINET_ID, cabinetNom: 'Cabinet Démo (fictif)',
  doitChangerMotDePasse: c.doitChangerMotDePasse,
  permissions: c.utilisateur.role === 'KINE' ? PERMISSIONS_KINE : PERMISSIONS_SECRETAIRE,
});
let idSeq = 0;
const log = (action: AuditLog['action'], u: { id: string; nom: string; prenom: string | null } | null, cible?: Utilisateur, type: string | null = null) =>
  journal.unshift({
    id: `29000000-0000-4000-8000-${String(++idSeq).padStart(12, '0')}`, occurredAt: new Date().toISOString(), utilisateurId: u?.id ?? null,
    utilisateurNom: u ? `${u.prenom} ${u.nom}` : null, action, ressourceType: cible ? 'UTILISATEUR' : type, ressourceId: cible?.id ?? null,
    ressourceLibelle: cible ? `${cible.prenom ?? ''} ${cible.nom}`.trim() : null, patientId: null, ip: '127.0.0.1',
  });

const CONFIG: ConfigPublique = { environnement: 'DEMO', donneesFictives: true };

/** Comme le vrai serveur : toute réponse /api/v1 sans cookie XSRF-TOKEN en pose un (valeur fictive). */
const poserCsrf = () => {
  if (typeof document !== 'undefined' && !document.cookie.includes('XSRF-TOKEN=')) {
    document.cookie = 'XSRF-TOKEN=mock-csrf-fictif; path=/; SameSite=Strict';
  }
};

/** Ligne d'audit d'une opération patient (le nom n'est jamais stocké : résolu à la lecture du journal). */
const logPatient = (action: AuditLog['action'], type: string | null, patientId: string | null) =>
  journal.unshift({
    id: `29000000-0000-4000-8000-${String(++idSeq).padStart(12, '0')}`, occurredAt: new Date().toISOString(), utilisateurId: courant?.id ?? null,
    utilisateurNom: courant ? `${courant.prenom ?? ''} ${courant.nom}`.trim() : null, action, ressourceType: type, ressourceId: patientId,
    ressourceLibelle: null, patientId, ip: '127.0.0.1',
  });

export const mockBackendInterceptor: HttpInterceptorFn = (req, next) => {
  const m = /\/api\/v1(\/[^?]*)/.exec(req.url);
  if (!m) return next(req);
  const path = m[1];
  poserCsrf();
  if (path === '/config' && req.method === 'GET') return ok(CONFIG);
  if (path === '/auth/login' && req.method === 'POST') {
    const b = req.body as { email: string; motDePasse: string };
    const compte = comptes.find((c) => c.utilisateur.email === b.email);
    const u = compte?.utilisateur;
    const verrouille = !!u?.verrouilleJusqua && new Date(u.verrouilleJusqua).getTime() > Date.now();
    if (!compte || !u?.actif || verrouille || b.motDePasse !== compte.motDePasse) {
      if (u?.actif && !verrouille && ++echecs >= 5) { u.verrouilleJusqua = new Date(Date.now() + 15 * 60_000).toISOString(); log('COMPTE_VERROUILLE', u, u); echecs = 0; }
      log('LOGIN_ECHEC', u ?? null);
      return probleme(401, 'IDENTIFIANTS_INVALIDES');
    }
    echecs = 0; u.derniereConnexion = new Date().toISOString(); courant = versMoi(compte); log('LOGIN', u);
    return ok(courant);
  }
  if (path === '/auth/logout') { log('LOGOUT', courant); courant = null; return ok(null, 204); }
  if (!courant) return probleme(401, 'NON_AUTHENTIFIE');
  if (path === '/auth/me') return ok(courant);
  if (path === '/auth/mot-de-passe') {
    const b = req.body as { ancien: string; nouveau: string };
    const c = comptes.find((x) => x.utilisateur.id === courant!.id)!;
    if (b.ancien !== c.motDePasse) return probleme(400, 'VALIDATION_ERROR', [{ field: 'ancien', code: 'MOT_DE_PASSE_INCORRECT' }]);
    c.motDePasse = b.nouveau; c.doitChangerMotDePasse = false; courant = versMoi(c);
    return ok(null, 204);
  }
  if (path === '/utilisateurs' && !courant.permissions.includes('UTILISATEUR_GERER')) return probleme(403, 'ACCES_REFUSE');
  if (path === '/utilisateurs' && req.method === 'GET') return ok(utilisateurs);
  if (path === '/utilisateurs' && req.method === 'POST') {
    const b = req.body as { email: string; nom: string; prenom?: string; motDePasseTemporaire?: string };
    if (utilisateurs.some((u) => u.email === b.email)) return probleme(409, 'EMAIL_DEJA_UTILISE');
    const u: Utilisateur = { id: crypto.randomUUID(), email: b.email, nom: b.nom, prenom: b.prenom ?? null, role: 'SECRETAIRE', actif: true, verrouilleJusqua: null, derniereConnexion: null };
    utilisateurs.push(u);
    comptes.push({ utilisateur: u, motDePasse: b.motDePasseTemporaire ?? 'motdepasse-temporaire-12', doitChangerMotDePasse: true });
    log('CREATE_UTILISATEUR', courant, u);
    return ok(u, 201);
  }
  const p = /^\/utilisateurs\/([^/]+)$/.exec(path);
  if (p && req.method === 'PATCH') {
    const u = utilisateurs.find((x) => x.id === p[1]);
    if (!u) return probleme(404, 'RESSOURCE_INTROUVABLE');
    const b = req.body as { actif?: boolean; deverrouiller?: boolean };
    if (b.actif !== undefined) u.actif = b.actif;
    if (b.deverrouiller) u.verrouilleJusqua = null;
    log('UPDATE_UTILISATEUR', courant, u);
    return ok({ ...u });
  }
  const reponsePatients = traiterPatients({ req, path, moi: courant, auditer: logPatient });
  if (reponsePatients) return reponsePatients;
  const reponseAgenda = traiterAgenda({ req, path, moi: courant, auditer: logPatient });
  if (reponseAgenda) return reponseAgenda;
  const reponsePec = traiterPec({ req, path, moi: courant, auditer: logPatient });
  if (reponsePec) return reponsePec;
  const reponseFacturePec = traiterFacturePec({ req, path, moi: courant, auditer: logPatient });
  if (reponseFacturePec) return reponseFacturePec;
  const reponseDeclaration = traiterDeclaration({ req, path, moi: courant, auditer: logPatient });
  if (reponseDeclaration) return reponseDeclaration;
  const reponseEncaissement = traiterEncaissement({ req, path, moi: courant, auditer: logPatient });
  if (reponseEncaissement) return reponseEncaissement;
  const reponsePremiersPas = traiterPremiersPas({ req, path, moi: courant, auditer: logPatient });
  if (reponsePremiersPas) return reponsePremiersPas;
  if (path === '/audit-logs') {
    if (!courant.permissions.includes('AUDIT_LIRE')) return probleme(403, 'ACCES_REFUSE');
    const q = req.params;
    const from = q.get('from'), to = q.get('to');
    const page = Number(q.get('page') ?? 0), size = Number(q.get('size') ?? 20);
    const erreurs: { field: string; code: string }[] = [];
    const filtrePatient = q.get('patientId');
    if (filtrePatient && !/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(filtrePatient)) erreurs.push({ field: 'patientId', code: 'INVALID_FORMAT' });
    if (from && to && from > to) erreurs.push({ field: 'to', code: 'OUT_OF_RANGE' });
    if (![20, 50, 100].includes(size)) erreurs.push({ field: 'size', code: 'OUT_OF_RANGE' });
    if (!Number.isInteger(page) || page < 0) erreurs.push({ field: 'page', code: 'OUT_OF_RANGE' });
    if (erreurs.length) return probleme(400, 'VALIDATION_ERROR', erreurs);
    let l = journal.filter((e) => !q.get('action') || e.action === q.get('action'));
    if (q.get('utilisateurId')) l = l.filter((e) => e.utilisateurId === q.get('utilisateurId'));
    if (filtrePatient) l = l.filter((e) => e.patientId === filtrePatient);
    if (from) l = l.filter((e) => e.occurredAt.slice(0, 10) >= from);
    if (to) l = l.filter((e) => e.occurredAt.slice(0, 10) <= to);
    const total = l.length;
    log('READ_AUDIT', courant, undefined, 'AUDIT');
    // Contrat v0.3 : le libellé d'un patient est calculé à la lecture ; nul si archivé ou introuvable (« patient indisponible »).
    const contenu = l.slice(page * size, (page + 1) * size).map((e) => (e.patientId ? { ...e, ressourceLibelle: libellePatient(e.patientId) } : e));
    return ok({ content: contenu, page, size, totalElements: total });
  }
  return next(req);
};
