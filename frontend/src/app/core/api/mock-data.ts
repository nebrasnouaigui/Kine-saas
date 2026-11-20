import { patientId } from './mock-patients';
import { AuditAction, AuditLog, Role, Utilisateur } from './models';

// Données FICTIVES du mock (ng serve --configuration mock). Importé uniquement par le mock : absent du build prod.
// Noms manifestement fictifs, e-mails @example.test, IP en plages de documentation (RFC 5737). Déterministe.

export const CABINET_ID = '00000000-0000-4000-8000-000000000001';
export const MDP_DEMO = 'motdepasse-demo-12';
export const MDP_TEMPORAIRE = 'motdepasse-temporaire-12';

const uid = (prefixe: number, n: number) => `${prefixe}0000000-0000-4000-8000-${String(n).padStart(12, '0')}`;

export interface CompteMock {
  utilisateur: Utilisateur;
  motDePasse: string;
  doitChangerMotDePasse: boolean;
}

export interface DonneesMock {
  comptes: CompteMock[];
  journal: AuditLog[];
}

const MIN = 60_000;
const JOUR = 24 * 60 * MIN;

/** PRNG déterministe (mulberry32) : mêmes données à chaque démarrage pour une même date. */
const prng = (graine: number) => () => {
  graine = (graine + 0x6d2b79f5) | 0;
  let t = Math.imul(graine ^ (graine >>> 15), 1 | graine);
  t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
  return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
};

export function creerDonneesMock(maintenant: Date = new Date()): DonneesMock {
  const now = maintenant.getTime();
  const alea = prng(20260101);

  const compte = (n: number, prenom: string, nom: string, email: string, role: Role,
    extra: Partial<Utilisateur> = {}, doitChanger = false, mdp = MDP_DEMO): CompteMock => ({
    utilisateur: { id: uid(1, n), email, nom, prenom, role, actif: true, verrouilleJusqua: null, derniereConnexion: null, ...extra },
    motDePasse: mdp, doitChangerMotDePasse: doitChanger,
  });

  const kine = compte(1, 'Kiné', 'Démo', 'kine@example.test', 'KINE');
  const secretaire = compte(2, 'Secrétaire', 'Démo', 'secretaire@example.test', 'SECRETAIRE');
  const sara = compte(3, 'Sara', 'Fictive', 'sara.fictive@example.test', 'SECRETAIRE');
  const karim = compte(4, 'Karim', 'Testeur', 'karim.testeur@example.test', 'SECRETAIRE');
  const leila = compte(5, 'Leila', 'Exemple', 'leila.exemple@example.test', 'SECRETAIRE');
  const yassine = compte(6, 'Yassine', 'Factice', 'yassine.factice@example.test', 'SECRETAIRE', { actif: false });
  const amel = compte(7, 'Amel', 'Bidon', 'amel.bidon@example.test', 'SECRETAIRE', { verrouilleJusqua: new Date(now + 12 * MIN).toISOString() });
  const nour = compte(8, 'Nour', 'Temporaire', 'nour.temporaire@example.test', 'SECRETAIRE', {}, true, MDP_TEMPORAIRE);
  const comptes = [kine, secretaire, sara, karim, leila, yassine, amel, nour];

  // Dernières connexions plausibles (les comptes jamais connectés restent à null).
  const dernieres: [CompteMock, number][] = [[kine, 3], [secretaire, 2], [sara, 1], [karim, 6 * 24 * 60 + 5], [leila, 4 * 24 * 60], [yassine, 9 * 24 * 60 + 30]];
  for (const [c, minutes] of dernieres) c.utilisateur.derniereConnexion = new Date(now - minutes * MIN).toISOString();

  const IPS = ['192.0.2.14', '192.0.2.27', '192.0.2.33', '192.0.2.41', '198.51.100.8', '198.51.100.22', '198.51.100.57', '198.51.100.90'];
  const ipDe = (c: CompteMock) => IPS[(Number(c.utilisateur.id.slice(-2)) * 3) % IPS.length];
  const ipExterne = () => `198.51.100.${200 + Math.floor(alea() * 50)}`;

  // Patients de la démo (mock-patients.ts) : le journal ne stocke que leur identifiant ; le nom est résolu à la lecture (S1-9).
  const patients = [1, 2, 3, 4, 5, 6].map((n) => ({ id: patientId(n) }));
  const archive = { id: patientId(19) }; // P19 archivé : « patient indisponible » dans le journal

  const journal: AuditLog[] = [];
  let seq = 0;
  /** Instant « il y a `jours` jours à hh:mm », jamais dans le futur. */
  const quand = (jours: number, h: number, m = 0) => {
    const d = new Date(now - jours * JOUR);
    d.setHours(h, m, 0, 0);
    return Math.min(d.getTime(), now - MIN);
  };
  const ajouter = (t: number, action: AuditAction, acteur: CompteMock | null, o: {
    type?: string; id?: string | null; libelle?: string | null; patientId?: string | null; ip?: string } = {}) => {
    const nomComplet = (c: CompteMock) => `${c.utilisateur.prenom} ${c.utilisateur.nom}`;
    journal.push({
      id: uid(2, ++seq), occurredAt: new Date(t).toISOString(),
      utilisateurId: acteur?.utilisateur.id ?? null, utilisateurNom: acteur ? nomComplet(acteur) : null,
      action, ressourceType: o.type ?? null, ressourceId: o.id ?? null, ressourceLibelle: o.libelle ?? null,
      patientId: o.patientId ?? null, ip: o.ip ?? (acteur ? ipDe(acteur) : ipExterne()),
    });
  };
  const cibleUtilisateur = (c: CompteMock) => ({
    type: 'UTILISATEUR', id: c.utilisateur.id, libelle: `${c.utilisateur.prenom} ${c.utilisateur.nom}`,
  });

  // Rythme quotidien : le kiné se connecte chaque jour ouvré ; une secrétaire un jour sur deux (connexion + déconnexion).
  const equipe = [secretaire, sara, leila, karim];
  for (let j = 0; j < 30; j++) {
    const jour = new Date(now - j * JOUR).getDay();
    if (jour === 0 || jour === 6) continue;
    ajouter(quand(j, 8, 20 + Math.floor(alea() * 25)), 'LOGIN', kine);
    if (j % 2 === 0) {
      const s = equipe[(j / 2) % equipe.length];
      ajouter(quand(j, 8, 50 + Math.floor(alea() * 8)), 'LOGIN', s);
      ajouter(quand(j, 17, 10 + Math.floor(alea() * 40)), 'LOGOUT', s);
    }
  }

  // Création des comptes par le kiné.
  [[28, sara], [27, karim], [21, leila], [21, yassine], [14, amel], [1, nour]].forEach(([j, c], i) =>
    ajouter(quand(j as number, 9, 5 + i), 'CREATE_UTILISATEUR', kine, cibleUtilisateur(c as CompteMock)));

  // Une faute de frappe de mot de passe ici ou là.
  ajouter(quand(25, 8, 12), 'LOGIN_ECHEC', sara);
  ajouter(quand(19, 8, 47), 'LOGIN_ECHEC', secretaire);
  ajouter(quand(11, 9, 2), 'LOGIN_ECHEC', kine);
  ajouter(quand(4, 8, 55), 'LOGIN_ECHEC', leila);

  // Tentatives sur des e-mails inconnus depuis une IP externe.
  [[23, 2, 14], [23, 2, 15], [23, 2, 16], [8, 22, 40], [8, 22, 41], [2, 3, 5]].forEach(([j, h, m]) =>
    ajouter(quand(j, h, m), 'LOGIN_ECHEC', null, { ip: '198.51.100.201' }));

  // Karim : 5 échecs, verrouillage, puis déverrouillage par le kiné.
  for (let i = 0; i < 5; i++) ajouter(quand(12, 10, 3 + i), 'LOGIN_ECHEC', karim);
  ajouter(quand(12, 10, 8), 'COMPTE_VERROUILLE', karim, cibleUtilisateur(karim));
  ajouter(quand(12, 10, 40), 'UPDATE_UTILISATEUR', kine, cibleUtilisateur(karim));

  // Amel : verrouillée en ce moment (cohérent avec verrouilleJusqua).
  for (let i = 0; i < 5; i++) ajouter(now - (25 - i) * MIN, 'LOGIN_ECHEC', amel);
  ajouter(now - 18 * MIN, 'COMPTE_VERROUILLE', amel, cibleUtilisateur(amel));

  // Yassine : désactivé par le kiné.
  ajouter(quand(9, 18, 30), 'UPDATE_UTILISATEUR', kine, cibleUtilisateur(yassine));

  // Consultation du journal.
  [25, 18, 12, 7, 3, 0].forEach((j, i) => ajouter(quand(j, 16, 20 + i), 'READ_AUDIT', kine, { type: 'AUDIT' }));

  // Activité sur les dossiers patients (fictifs).
  const [p1, p2, p3, p4, p5, p6] = patients;
  const pat = (p: { id: string }, type = 'PATIENT') => ({ type, id: p.id, patientId: p.id });
  ajouter(quand(26, 9, 30), 'CREATE_PATIENT', secretaire, pat(p1));
  ajouter(quand(26, 9, 41), 'CREATE_CONSENTEMENT', secretaire, pat(p1, 'CONSENTEMENT'));
  ajouter(quand(22, 14, 10), 'CREATE_PATIENT', sara, pat(p2));
  ajouter(quand(22, 14, 22), 'CREATE_CONSENTEMENT', sara, pat(p2, 'CONSENTEMENT'));
  ajouter(quand(20, 10, 15), 'SEARCH_PATIENT', secretaire, { type: 'PATIENT' });
  ajouter(quand(20, 10, 16), 'READ_PATIENT', secretaire, pat(p1));
  ajouter(quand(17, 11, 5), 'CREATE_SERIE', kine, pat(p1, 'SERIE'));
  ajouter(quand(16, 15, 0), 'CREATE_PATIENT', leila, pat(p3));
  ajouter(quand(13, 9, 45), 'UPDATE_PATIENT', secretaire, pat(p2));
  ajouter(quand(10, 8, 59), 'LIST_RDV', sara, { type: 'RENDEZ_VOUS' });
  ajouter(quand(10, 9, 12), 'UPDATE_RDV', sara, pat(p3, 'RENDEZ_VOUS'));
  ajouter(quand(6, 14, 40), 'UPDATE_CONSENTEMENT', kine, pat(p2, 'CONSENTEMENT'));
  ajouter(quand(5, 9, 20), 'CREATE_PATIENT', secretaire, pat(p4));
  ajouter(quand(3, 11, 30), 'READ_PATIENT', kine, pat(p4));
  ajouter(quand(2, 10, 5), 'CREATE_SERIE', kine, pat(p5, 'SERIE'));
  ajouter(quand(1, 15, 10), 'UPDATE_PATIENT', leila, pat(p5));
  ajouter(quand(0, 9, 0), 'SEARCH_PATIENT', sara, { type: 'PATIENT' });
  ajouter(quand(0, 9, 5), 'READ_PATIENT', sara, pat(p6));
  ajouter(quand(24, 10, 0), 'CREATE_PATIENT', secretaire, pat(archive));
  ajouter(quand(8, 16, 30), 'READ_PATIENT', kine, pat(archive));

  journal.sort((a, b) => b.occurredAt.localeCompare(a.occurredAt));
  return { comptes, journal };
}
