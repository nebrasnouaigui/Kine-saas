import { HttpInterceptorFn, HttpResponse, HttpErrorResponse } from '@angular/common/http';
import { delay, of, throwError } from 'rxjs';
import { AuditLog, ConfigPublique, Moi, Utilisateur } from './models';

// Mock du contrat S1 pour développer sans back (ng serve --configuration mock). Données fictives uniquement.
const CAB = '00000000-0000-4000-8000-000000000001';
const kine: Moi = {
  id: '10000000-0000-4000-8000-000000000001', email: 'kine@example.test', nom: 'Démo', prenom: 'Kiné',
  role: 'KINE', cabinetId: CAB, cabinetNom: 'Cabinet Démo (fictif)', doitChangerMotDePasse: false,
  permissions: ['UTILISATEUR_GERER', 'AUDIT_LIRE', 'PATIENT_LIRE', 'PATIENT_ECRIRE', 'AGENDA_LIRE', 'AGENDA_ECRIRE'],
};
const secretaire: Moi = {
  ...kine, id: '10000000-0000-4000-8000-000000000002', email: 'secretaire@example.test', nom: 'Démo',
  prenom: 'Secrétaire', role: 'SECRETAIRE', permissions: ['PATIENT_LIRE', 'PATIENT_ECRIRE', 'AGENDA_LIRE', 'AGENDA_ECRIRE'],
};
let courant: Moi | null = null;
let echecs = 0;
const utilisateurs: Utilisateur[] = [
  { id: kine.id, email: kine.email, nom: kine.nom, prenom: kine.prenom, role: 'KINE', actif: true, verrouilleJusqua: null, derniereConnexion: null },
  { id: secretaire.id, email: secretaire.email, nom: secretaire.nom, prenom: secretaire.prenom, role: 'SECRETAIRE', actif: true, verrouilleJusqua: null, derniereConnexion: null },
];
const journal: AuditLog[] = [];
const log = (action: AuditLog['action'], u: Moi | null, cible?: Utilisateur) =>
  journal.unshift({
    id: crypto.randomUUID(), occurredAt: new Date().toISOString(), utilisateurId: u?.id ?? null,
    utilisateurNom: u ? `${u.prenom} ${u.nom}` : null, action, ressourceType: cible ? 'UTILISATEUR' : null, ressourceId: cible?.id ?? null,
    ressourceLibelle: cible ? `${cible.prenom ?? ''} ${cible.nom}`.trim() : null, patientId: null, ip: '127.0.0.1',
  });

const CONFIG: ConfigPublique = { environnement: 'DEMO', donneesFictives: true };

/** Comme le vrai serveur : toute réponse /api/v1 sans cookie XSRF-TOKEN en pose un (valeur fictive). */
const poserCsrf = () => {
  if (typeof document !== 'undefined' && !document.cookie.includes('XSRF-TOKEN=')) {
    document.cookie = 'XSRF-TOKEN=mock-csrf-fictif; path=/; SameSite=Strict';
  }
};

const probleme = (status: number, code: string, errors?: unknown[]) =>
  throwError(() => new HttpErrorResponse({ status, error: { status, code, errors } }));
const ok = <T>(body: T, status = 200) => of(new HttpResponse({ status, body })).pipe(delay(150));

export const mockBackendInterceptor: HttpInterceptorFn = (req, next) => {
  const m = /\/api\/v1(\/[^?]*)/.exec(req.url);
  if (!m) return next(req);
  const path = m[1];
  poserCsrf();
  if (path === '/config' && req.method === 'GET') return ok(CONFIG);
  if (path === '/auth/login' && req.method === 'POST') {
    const b = req.body as { email: string; motDePasse: string };
    const cible = [kine, secretaire].find((u) => u.email === b.email);
    if (!cible || b.motDePasse !== 'motdepasse-demo-12') {
      if (cible && ++echecs >= 5) log('COMPTE_VERROUILLE', cible);
      log('LOGIN_ECHEC', cible ?? null);
      return probleme(401, 'IDENTIFIANTS_INVALIDES');
    }
    echecs = 0; courant = cible; log('LOGIN', cible);
    return ok(cible);
  }
  if (path === '/auth/logout') { log('LOGOUT', courant); courant = null; return ok(null, 204); }
  if (!courant) return probleme(401, 'NON_AUTHENTIFIE');
  if (path === '/auth/me') return ok(courant);
  if (path === '/auth/mot-de-passe') return ok(null, 204);
  if (path === '/utilisateurs' && !courant.permissions.includes('UTILISATEUR_GERER')) return probleme(403, 'ACCES_REFUSE');
  if (path === '/utilisateurs' && req.method === 'GET') return ok(utilisateurs);
  if (path === '/utilisateurs' && req.method === 'POST') {
    const b = req.body as { email: string; nom: string; prenom?: string };
    if (utilisateurs.some((u) => u.email === b.email)) return probleme(409, 'EMAIL_DEJA_UTILISE');
    const u: Utilisateur = { id: crypto.randomUUID(), email: b.email, nom: b.nom, prenom: b.prenom ?? null, role: 'SECRETAIRE', actif: true, verrouilleJusqua: null, derniereConnexion: null };
    utilisateurs.push(u); log('CREATE_UTILISATEUR', courant, u);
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
  if (path === '/audit-logs') {
    if (!courant.permissions.includes('AUDIT_LIRE')) return probleme(403, 'ACCES_REFUSE');
    const q = req.params;
    let l = journal.filter((e) => !q.get('action') || e.action === q.get('action'));
    const from = q.get('from'), to = q.get('to');
    if (from) l = l.filter((e) => e.occurredAt.slice(0, 10) >= from);
    if (to) l = l.filter((e) => e.occurredAt.slice(0, 10) <= to);
    const page = Number(q.get('page') ?? 0), size = Number(q.get('size') ?? 20);
    return ok({ content: l.slice(page * size, (page + 1) * size), page, size, totalElements: l.length });
  }
  return next(req);
};
