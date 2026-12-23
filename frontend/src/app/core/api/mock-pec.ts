import { HttpEvent } from '@angular/common/http';
import { Observable } from 'rxjs';
import { jourDe } from '../i18n/dates-cabinet';
import { PatientRef } from './agenda.models';
import { RefDeclaration } from './declaration.models';
import {
  KINE_PRATICIEN_ID, PRATICIEN_UNIQUE, PecMock, codePec, compteursDe, declarationDeFacture, facturePecActive, pecParId, pecs, placesPec, praticiens, rdvs, series,
} from './mock-etat';
import { parametresMock } from './mock-agenda';
import { ok, probleme } from './mock-http';
import { ContexteMock, donneesPourPec, patientId, resumePatient } from './mock-patients';
import { FacturationPec, LigneFacturePec, RefusFacturation, SeanceNonFacturable, SignalFacturation } from './facture-pec.models';
import { MemoireSeances } from './memoire.models';
import { AccordRequest, DECISIONS_ACCORD, Pec, PecPreSaisie, PecResume, QUALITES_PEC, QualitePec, StatutCycle } from './pec.models';
import { CentreCnam } from './referentiel.models';

// Mock du contrat S4 (openapi v0.6.0, tags pec et referentiels) pour développer sans back (ng serve --configuration mock).
// Importé uniquement par le mock : absent du build de production. DONNÉES ENTIÈREMENT FICTIVES : codes de démonstration (99/2026/0001),
// n° d'assuré fictifs 9900xxxx. Les règles (accord, confirmation, figement, rattachement) imitent le serveur POUR LE MOCK.
// Les 57 bureaux sont ceux de docs/recherche/ref-bureaux-cnam.md, noms tels qu'observés (source non officielle, sans fax ni téléphone).

const BUREAUX: [string, string, string][] = [
  ['10', 'Ariana', '2080'], ['11', 'Sidi hsine', '1095'], ['12', 'Manouba', '2086'], ['13', 'Ben Arous', '2013'], ['14', 'Hammem Lif', '2050'],
  ['15', 'Elmourouj', '2074'], ['16', 'Nabeul', '8000'], ['17', 'Slimane', '8020'], ['18', 'Manzel Tmime', '8080'], ['19', 'Zaghouan', '1100'],
  ['20', 'Mjaz Elbeb', '7090'], ['22', 'Bizerte', '7000'], ['23', 'Manzel Bourguiba', '7050'], ['25', 'Béja', '9000'], ['26', 'Ras Jbal', '7070'],
  ['27', 'Eljadida', '1124'], ['28', 'Jandouba', '8100'], ['29', 'Bousalem', '8170'], ['30', 'Hammamet', '3200'], ['31', 'Kef', '7100'],
  ['34', 'Siliana', '6100'], ['37', 'Kairouan', '3100'], ['40', 'Kasserine', '1200'], ['43', 'Sidi Bouzid', '9100'], ['44', 'Jammel', '5020'],
  ['45', 'Eljam', '5160'], ['46', 'Sousse', '4000'], ['47', 'Hammame Sousse', '4011'], ['48', 'Msaken', '4070'], ['49', 'Monastir', '5000'],
  ['50', 'Ksar hlel', '5070'], ['51', 'Jebiniana', '3080'], ['52', 'Mahdia', '5100'], ['53', 'Sfax Nord', '3027'], ['54', 'Mahrès', '3060'],
  ['55', 'Sfax Ville', '3001'], ['56', 'Sakit Zit', '3021'], ['58', 'Gafsa', '2100'], ['59', 'Métlaoui', '2130'], ['61', 'Tozeur', '2210'],
  ['62', 'Sfax Ouest', '3052'], ['64', 'Kébili', '4200'], ['66', 'El Hamma', '6013'], ['67', 'Gabes', '6001'], ['70', 'Médenine', '4100'],
  ['71', 'Djerba', '4180'], ['72', 'Zarzis', '4170'], ['73', 'Tataouine', '3200'], ['80', 'Tunis 2', '1002'], ['81', 'Tunis 1', '1002'],
  ['82', 'Marsa', '2070'], ['83', 'Tunis 4', '1008'], ['84', 'Bardo', '2000'], ['85', 'Tunis 3', '1073'], ['86', 'Khair eddine', '2025'],
  ['87', 'Cité tathamen', '2041'], ['88', 'Manzel', '2093'],
];
export const CENTRES_MOCK: CentreCnam[] = BUREAUX.map(([code, nom, codePostal]) => ({ code, nom, codePostal, actif: true }));
const nomBureau = (code: string): string | null => CENTRES_MOCK.find((c) => c.code === code)?.nom ?? null;

/** S7a : déclaration active d'une facture (contrat 0.12.0, `FactureRef.declaration`), nulle hors déclaration. */
const refDeclaration = (factureId: string): RefDeclaration | null => {
  const d = declarationDeFacture.de(factureId);
  return d ? { id: d.id, codeAffiche: d.codeAffiche, statut: d.statut, dateDepot: d.dateDepot ?? null } : null;
};

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const pecIdDe = (n: number): string => `50000000-0000-4000-8000-${String(n).padStart(12, '0')}`;
let seqPec = 0;

interface Champ { field: string; code: string; params: Record<string, unknown> }
const e = (field: string, code: string): Champ => ({ field, code, params: {} });
const lire = (corps: unknown): Record<string, unknown> => (corps && typeof corps === 'object' ? (corps as Record<string, unknown>) : {});
const present = (v: unknown): boolean => v !== undefined && v !== null;
const verrouillee = (p: PecMock): boolean => p.statutCycle === 'DEPOSEE' || p.statutCycle === 'REMBOURSEE';

/** Champs figés après la CONFIRMEE (ordre canonique de la réponse PEC_FIGEE). */
const CHAMPS_FIGES = ['bureauCnam', 'annee', 'numeroOrdre', 'qualite', 'affiliationRacine', 'affiliationCle', 'nomAssure', 'nbPrescrites', 'tarifCnamMillimes'] as const;

/** (Ré)initialise les PEC fictives (jeu du plan S4, section 5, version réduite). À appeler APRÈS reinitialiserAgenda. */
export function reinitialiserPec(maintenant: Date = new Date()): void {
  pecs.length = 0;
  seqPec = 0;
  const poser = (
    patient: number, bureau: string, numero: number, prescrites: number, accord: PecMock['statutAccord'], autorisees: number, cycle: StatutCycle,
    racine: string, cle: string, rattacher: boolean,
  ): void => {
    const p: PecMock = {
      id: pecIdDe(++seqPec), patientId: patientId(patient), responsableId: KINE_PRATICIEN_ID, bureauCnam: bureau, annee: 2026, numeroOrdre: numero,
      qualite: 'ASSURE', affiliationRacine: racine, affiliationCle: cle, nomAssure: null, nbPrescrites: prescrites, nbAutorisees: autorisees,
      statutAccord: accord, statutCycle: cycle, tarifCnamMillimes: 11500, frequenceParSemaine: 3, referenceOrdonnance: null, version: 0,
      createdAt: maintenant.toISOString(),
    };
    pecs.push(p);
    if (!rattacher) return;
    for (const s of series.filter((x) => x.patientId === p.patientId)) {
      s.pecId = p.id;
      for (const r of rdvs.filter((x) => x.serieId === s.id)) r.pecId = p.id;
    }
  };
  poser(1, '13', 1, 10, 'REDUITE', 8, 'BROUILLON', '99000001', '12', true); // E1 : à confirmer en démo
  poser(4, '13', 2, 10, 'ACCORDEE', 10, 'CONFIRMEE', '99000004', '14', true); // E2
  poser(7, '85', 1, 6, 'ACCORDEE', 6, 'CONFIRMEE', '99000007', '17', true); // E5 (première PEC de P07)
  poser(7, '99', 1, 10, 'EN_ATTENTE', 0, 'BROUILLON', '99000107', '18', false); // E6 : bureau inconnu, n° d'assuré DIFFÉRENT de E5
  poser(9, '14', 1, 4, 'EN_ATTENTE', 0, 'BROUILLON', '99000009', '19', false); // E9 : séances déjà faites à rattacher après coup (S4-19)
}
reinitialiserPec();

const refPatient = (id: string): PatientRef => {
  const p = resumePatient(id);
  return p ? { id: p.id, nom: p.nom, prenom: p.prenom, consentementRecueilli: p.consentementRecueilli } : { id, nom: '', prenom: '', consentementRecueilli: false };
};

const manquants = (p: PecMock): string[] => {
  const m: string[] = [];
  if (!p.affiliationRacine) m.push('affiliationRacine');
  if (!p.affiliationCle) m.push('affiliationCle');
  if (!(p.nbPrescrites > 0)) m.push('nbPrescrites');
  if (!(p.tarifCnamMillimes && p.tarifCnamMillimes > 0)) m.push('tarifCnamMillimes');
  return m;
};

function versPec(p: PecMock): Pec {
  const faites = rdvs.filter((r) => r.pecId === p.id && r.statut === 'EFFECTUE').map((r) => r.debut).sort((a, b) => a - b);
  const nom = nomBureau(p.bureauCnam);
  return {
    id: p.id, version: p.version, patient: refPatient(p.patientId), responsable: praticiens.find((x) => x.id === p.responsableId) ?? PRATICIEN_UNIQUE,
    bureauCnam: p.bureauCnam, bureauCnamNom: nom, annee: p.annee, numeroOrdre: p.numeroOrdre, code: codePec(p), qualite: p.qualite,
    affiliationRacine: p.affiliationRacine, affiliationCle: p.affiliationCle, nomAssure: p.nomAssure, nbPrescrites: p.nbPrescrites,
    nbAutorisees: p.nbAutorisees, statutAccord: p.statutAccord, statutCycle: p.statutCycle, tarifCnamMillimes: p.tarifCnamMillimes,
    frequenceParSemaine: p.frequenceParSemaine, referenceOrdonnance: p.referenceOrdonnance, compteurs: compteursDe(p),
    premiereSeance: faites.length ? jourDe(new Date(faites[0]), 'Africa/Tunis') : null,
    derniereSeance: faites.length ? jourDe(new Date(faites[faites.length - 1]), 'Africa/Tunis') : null,
    champsManquantsPourConfirmer: manquants(p), avertissements: nom ? [] : ['BUREAU_CNAM_INCONNU'], createdAt: p.createdAt,
  };
}

const versResume = (p: PecMock): PecResume => ({
  id: p.id, patientId: p.patientId, code: codePec(p), bureauCnam: p.bureauCnam, bureauCnamNom: nomBureau(p.bureauCnam), statutAccord: p.statutAccord, statutCycle: p.statutCycle,
  compteurs: compteursDe(p),
});

/** Valide les champs présents ; `creation` exige les champs obligatoires. */
function valider(b: Record<string, unknown>, creation: boolean): Champ[] {
  const err: Champ[] = [];
  const texte = (champ: string, max: number, requis: boolean, min = 0) => {
    const v = b[champ];
    if (!present(v)) { if (requis) err.push(e(champ, 'REQUIRED')); return; }
    if (typeof v !== 'string') err.push(e(champ, 'INVALID_FORMAT'));
    else if (requis && !v.trim()) err.push(e(champ, 'REQUIRED'));
    else if (v.length > max || v.length < min) err.push(e(champ, 'INVALID_LENGTH'));
  };
  const entier = (champ: string, mini: number, maxi: number, requis: boolean) => {
    const v = b[champ];
    if (!present(v)) { if (requis) err.push(e(champ, 'REQUIRED')); return; }
    if (!Number.isInteger(v) || (v as number) < mini || (v as number) > maxi) err.push(e(champ, 'OUT_OF_RANGE'));
  };
  texte('bureauCnam', 10, creation || b['bureauCnam'] !== undefined);
  entier('annee', 2000, 2100, creation);
  entier('numeroOrdre', 1, 1_000_000, creation);
  entier('nbPrescrites', 0, 200, creation);
  entier('tarifCnamMillimes', 1, Number.MAX_SAFE_INTEGER, false);
  entier('frequenceParSemaine', 1, 7, false);
  texte('affiliationRacine', 20, false);
  texte('affiliationCle', 10, false);
  texte('nomAssure', 200, false);
  texte('referenceOrdonnance', 60, false);
  if (present(b['qualite']) && !(QUALITES_PEC as readonly unknown[]).includes(b['qualite'])) err.push(e('qualite', 'INVALID_FORMAT'));
  return err;
}

const texteOuNul = (v: unknown): string | null => (typeof v === 'string' && v.trim() ? v.trim() : null);

/** Résolution du responsable comme un praticien (ADR-020) : jamais imposé quand plusieurs choix existent pour une secrétaire. */
function resoudreResponsable(ctx: ContexteMock, b: Record<string, unknown>): { id: string } | { champ: Champ } {
  if (present(b['responsableId'])) {
    const p = praticiens.find((x) => x.id === b['responsableId']);
    return p ? { id: p.id } : { champ: e('responsableId', 'PRATICIEN_INVALIDE') };
  }
  if (praticiens.length === 1) return { id: praticiens[0].id };
  const moi = praticiens.find((x) => x.id === ctx.moi.id);
  return moi ? { id: moi.id } : { champ: e('responsableId', 'REQUIRED') };
}

const codeDejaPris = (p: Pick<PecMock, 'bureauCnam' | 'annee' | 'numeroOrdre'>, sauf?: string): boolean =>
  pecs.some((x) => x.id !== sauf && x.bureauCnam === p.bureauCnam && x.annee === p.annee && x.numeroOrdre === p.numeroOrdre);

function decouper(affiliation: string | null): { racine: string | null; cle: string | null } {
  if (!affiliation) return { racine: null, cle: null };
  const i = Math.max(affiliation.lastIndexOf('/'), affiliation.lastIndexOf('-'), affiliation.lastIndexOf(' '));
  if (i <= 0) return { racine: affiliation, cle: null };
  return { racine: affiliation.slice(0, i).trim(), cle: affiliation.slice(i + 1).trim() || null };
}

const TAUX_TVA_MOCK_BP = 700;
const nomDe = (id: string): string => {
  const x = praticiens.find((r) => r.id === id) ?? PRATICIEN_UNIQUE;
  return `${x.prenom ?? ''} ${x.nom}`.trim();
};
const patientNom = (id: string) => {
  const p = resumePatient(id);
  return { id, nom: p?.nom ?? '', prenom: p?.prenom ?? '' };
};
const effectuees = (p: PecMock) =>
  rdvs.filter((r) => r.pecId === p.id && r.statut === 'EFFECTUE').sort((a, b) => a.debut - b.debut || a.id.localeCompare(b.id));
const jourLocal = (ms: number): string => jourDe(new Date(ms), 'Africa/Tunis');

export function memoireDe(p: PecMock): MemoireSeances {
  const jours = effectuees(p).filter((r) => !r.horsAccord).map((r) => jourLocal(r.debut));
  return {
    patient: patientNom(p.patientId), pecCode: codePec(p), praticienNom: nomDe(p.responsableId), cabinetNom: 'Cabinet Démo (fictif)',
    dateEdition: jourDe(new Date(), 'Africa/Tunis'), seances: jours, nbSeances: jours.length, premiereSeance: jours[0] ?? null,
    derniereSeance: jours[jours.length - 1] ?? null, frequenceParSemaine: p.frequenceParSemaine,
    nbHorsAccordNonInclues: effectuees(p).filter((r) => r.horsAccord).length,
  };
}

/** Aperçu de la base PART_CNAM : hors accord d'abord non facturables, puis les séances au-delà du nombre autorisé ; HT arrondi au millime. */
export function apercuFacturation(p: PecMock): FacturationPec {
  const tarif = p.tarifCnamMillimes;
  const normales = effectuees(p).filter((r) => !r.horsAccord);
  const facturables: LigneFacturePec[] = normales.slice(0, p.nbAutorisees).map((r) => ({ rendezVousId: r.id, dateSeance: jourLocal(r.debut), montantTtcMillimes: tarif ?? 0 }));
  const non: SeanceNonFacturable[] = [
    ...effectuees(p).filter((r) => r.horsAccord).map((r) => ({ rendezVousId: r.id, dateSeance: jourLocal(r.debut), raison: 'HORS_ACCORD' })),
    ...normales.slice(p.nbAutorisees).map((r) => ({ rendezVousId: r.id, dateSeance: jourLocal(r.debut), raison: 'AU_DELA_ACCORD' })),
  ].sort((a, b) => a.dateSeance.localeCompare(b.dateSeance));
  const total = facturables.reduce((n, l) => n + l.montantTtcMillimes, 0);
  const ht = Math.round((total * 10000) / (10000 + TAUX_TVA_MOCK_BP));
  const c = compteursDe(p);
  // Signaux calculés à la lecture, jamais stockés : la facture active n'est JAMAIS modifiée.
  const active = facturePecActive(p.id);
  const signaux: SignalFacturation[] = [];
  if (active && facturables.some((l) => !active.lignes.some((x) => x.rendezVousId === l.rendezVousId))) signaux.push('SEANCES_NON_FACTUREES');
  if (active && active.lignes.length > p.nbAutorisees) signaux.push('ACCORD_REDUIT_APRES_FACTURE');
  let refus: RefusFacturation | null = null;
  if (verrouillee(p)) refus = 'PEC_VERROUILLEE';
  else if (p.statutCycle !== 'CONFIRMEE') refus = 'PEC_NON_CONFIRMEE';
  else if (p.statutAccord === 'EN_ATTENTE' || p.statutAccord === 'REFUSEE') refus = 'ACCORD_REQUIS';
  else if (!tarif) refus = 'TARIF_PEC_MANQUANT';
  else if (!facturables.length) refus = 'AUCUNE_SEANCE_FACTURABLE';
  return {
    pecId: p.id, patient: patientNom(p.patientId), pecCode: codePec(p), praticienNom: nomDe(p.responsableId), base: 'PART_CNAM', essai: !parametresMock().facturationReelle, generable: refus === null, refus,
    factureActive: active ? { id: active.id, numeroAffiche: active.numeroAffiche, statut: active.statut, type: active.type, essai: active.essai, declaration: refDeclaration(active.id) } : null, tarifCnamMillimes: tarif, seancesFacturables: facturables, seancesNonFacturables: non, totalTtcMillimes: total, totalHtMillimes: ht,
    totalTvaMillimes: total - ht, tauxTvaBp: TAUX_TVA_MOCK_BP, faites: c.faites, planifiees: c.planifiees, restantes: c.restantes ?? null, signaux,
  };
}

export function traiterPec(ctx: ContexteMock): Observable<HttpEvent<unknown>> | null {
  const { req, path, moi } = ctx;
  const peut = (perm: string) => moi.permissions.includes(perm as (typeof moi.permissions)[number]);
  const ecrire = () => peut('PRISE_EN_CHARGE_ECRIRE') && peut('AGENDA_ECRIRE');

  if (path === '/referentiels/centres-cnam' && req.method === 'GET') {
    return peut('PRISE_EN_CHARGE_LIRE') ? ok(CENTRES_MOCK) : probleme(403, 'ACCES_REFUSE');
  }
  if (!path.startsWith('/pec')) return null;

  if (path === '/pec/pre-saisie' && req.method === 'GET') {
    if (!peut('PRISE_EN_CHARGE_LIRE')) return probleme(403, 'ACCES_REFUSE');
    const id = req.params.get('patientId');
    if (!id) return probleme(400, 'VALIDATION_ERROR', [e('patientId', 'REQUIRED')]);
    const d = UUID.test(id) ? donneesPourPec(id) : null;
    if (!d) return probleme(404, 'RESSOURCE_INTROUVABLE');
    ctx.auditer('READ_PEC', 'PEC', id);
    const { racine, cle } = decouper(d.numeroAffiliation);
    const defaut = praticiens.length === 1 ? praticiens[0] : (praticiens.find((x) => x.id === moi.id) ?? null);
    const corps: PecPreSaisie = {
      patient: refPatient(id), typeAssure: d.typeAssure, qualiteSuggeree: d.typeAssure === 'ASSURE_PRINCIPAL' ? 'ASSURE' : null,
      affiliationRacine: racine, affiliationCle: cle, responsableParDefaut: defaut,
    };
    return ok(corps);
  }

  if (path === '/pec' && req.method === 'GET') {
    if (!peut('PRISE_EN_CHARGE_LIRE')) return probleme(403, 'ACCES_REFUSE');
    const q = req.params;
    const pid = q.get('patientId');
    if (pid && !UUID.test(pid)) return probleme(400, 'VALIDATION_ERROR', [e('patientId', 'INVALID_FORMAT')]);
    const page = Number(q.get('page') ?? 0), size = Number(q.get('size') ?? 20);
    const cycle = q.get('statutCycle');
    const l = pecs.filter((p) => (!pid || p.patientId === pid) && (!cycle || p.statutCycle === cycle));
    ctx.auditer('LIST_PEC', 'PEC', pid);
    return ok({ content: l.slice(page * size, (page + 1) * size).map(versResume), page, size, totalElements: l.length });
  }

  if (path === '/pec' && req.method === 'POST') {
    if (!ecrire()) return probleme(403, 'ACCES_REFUSE');
    const b = lire(req.body);
    const erreurs = valider(b, true);
    const resp = resoudreResponsable(ctx, b);
    if ('champ' in resp) erreurs.push(resp.champ);
    if (erreurs.length) return probleme(400, 'VALIDATION_ERROR', erreurs);
    const pid = b['patientId'];
    if (typeof pid !== 'string' || !UUID.test(pid) || !resumePatient(pid)) return probleme(404, 'RESSOURCE_INTROUVABLE');
    const p: PecMock = {
      id: pecIdDe(100 + ++seqPec), patientId: pid, responsableId: (resp as { id: string }).id, bureauCnam: String(b['bureauCnam']).trim(),
      annee: b['annee'] as number, numeroOrdre: b['numeroOrdre'] as number, qualite: (b['qualite'] as QualitePec | null | undefined) ?? null,
      affiliationRacine: texteOuNul(b['affiliationRacine']), affiliationCle: texteOuNul(b['affiliationCle']), nomAssure: texteOuNul(b['nomAssure']),
      nbPrescrites: b['nbPrescrites'] as number, nbAutorisees: 0, statutAccord: 'EN_ATTENTE', statutCycle: 'BROUILLON',
      tarifCnamMillimes: (b['tarifCnamMillimes'] as number | null | undefined) ?? null, frequenceParSemaine: (b['frequenceParSemaine'] as number | null | undefined) ?? null,
      referenceOrdonnance: texteOuNul(b['referenceOrdonnance']), version: 0, createdAt: new Date().toISOString(),
    };
    if (codeDejaPris(p)) return probleme(409, 'CODE_PEC_DEJA_UTILISE');
    pecs.push(p);
    ctx.auditer('CREATE_PEC', 'PEC', pid);
    return ok(versPec(p), 201);
  }

  // S6b lot 1 (contrat 0.9.0) : lectures seules, rien n'est écrit. Taux de TVA du mock : 7 % (taux courant indicatif).
  const lecture = /^\/pec\/([^/]+)\/(memoire-seances|facturation)$/.exec(path);
  if (lecture && req.method === 'GET') {
    const permission = lecture[2] === 'facturation' ? 'FACTURE_PEC_GERER' : 'MEMOIRE_SEANCES_LIRE';
    if (!peut(permission)) return probleme(403, 'ACCES_REFUSE');
    const cible = UUID.test(lecture[1]) ? pecParId(lecture[1]) : undefined;
    if (!cible || !resumePatient(cible.patientId)) return probleme(404, 'RESSOURCE_INTROUVABLE');
    ctx.auditer(lecture[2] === 'facturation' ? 'READ_FACTURATION_PEC' : 'READ_MEMOIRE_SEANCES', 'PEC', cible.patientId);
    return ok(lecture[2] === 'facturation' ? apercuFacturation(cible) : memoireDe(cible));
  }

  const m = /^\/pec\/([^/]+)(\/accord|\/confirmation|\/reouverture|\/rattachements)?$/.exec(path);
  if (!m) return null;
  const p = UUID.test(m[1]) ? pecParId(m[1]) : undefined;
  if (!p) return probleme(404, 'RESSOURCE_INTROUVABLE');
  const op = m[2];

  if (!op && req.method === 'GET') {
    if (!peut('PRISE_EN_CHARGE_LIRE')) return probleme(403, 'ACCES_REFUSE');
    ctx.auditer('READ_PEC', 'PEC', p.patientId);
    return ok(versPec(p));
  }
  if (req.method !== 'PUT' && req.method !== 'POST') return null;
  if (!ecrire()) return probleme(403, 'ACCES_REFUSE');
  const b = lire(req.body);

  if (op === '/rattachements') {
    if (verrouillee(p)) return probleme(409, 'PEC_VERROUILLEE');
    const sid = b['serieId'];
    if (typeof sid !== 'string' || !sid) return probleme(400, 'VALIDATION_ERROR', [e('serieId', 'REQUIRED')]);
    const serie = UUID.test(sid) ? series.find((x) => x.id === sid) : undefined;
    if (!serie) return probleme(404, 'RESSOURCE_INTROUVABLE');
    if (serie.patientId !== p.patientId) return probleme(400, 'VALIDATION_ERROR', [e('serieId', 'INVALID')]);
    // Aucune comparaison entre la date d'une séance et celle de la PEC : seul le nombre de places autorisées restantes compte (S4-19).
    const lot = rdvs.filter((r) => r.serieId === serie.id && !r.pecId);
    const effectues = lot.filter((r) => r.statut === 'EFFECTUE').sort((x, y) => x.debut - y.debut || x.id.localeCompare(y.id));
    const { accordEnAttente, places } = placesPec(p);
    const surplus = accordEnAttente ? [] : effectues.slice(places);
    if (surplus.length && b['confirmerHorsAccord'] !== true) {
      return probleme(409, 'HORS_ACCORD_CONFIRMATION_REQUISE', undefined, { nbHorsAccord: surplus.length });
    }
    for (const r of lot) {
      r.pecId = p.id;
      r.horsAccord = surplus.includes(r);
      r.version += 1;
    }
    serie.pecId = p.id;
    ctx.auditer('UPDATE_PEC', 'PEC', p.patientId);
    return ok(versPec(p));
  }

  if (typeof b['version'] !== 'number') return probleme(400, 'VALIDATION_ERROR', [e('version', 'REQUIRED')]);
  if (!op && req.method === 'PUT') {
    if (verrouillee(p)) return probleme(409, 'PEC_VERROUILLEE');
    const erreurs = valider(b, false);
    if (present(b['responsableId'])) {
      const r = resoudreResponsable(ctx, b);
      if ('champ' in r) erreurs.push(r.champ);
    }
    if (erreurs.length) return probleme(400, 'VALIDATION_ERROR', erreurs);
    if (b['version'] !== p.version) return probleme(409, 'VERSION_CONFLICT');
    // `statutCycle` n'est jamais modifiable par cette opération : propriété ignorée (S4-17).
    const courant = p as unknown as Record<string, unknown>;
    if (p.statutCycle === 'CONFIRMEE') {
      const figes = CHAMPS_FIGES.filter((c) => b[c] !== undefined && b[c] !== courant[c]);
      if (figes.length) return probleme(409, 'PEC_FIGEE', undefined, { champsManquants: figes });
    }
    const apres = { ...p, bureauCnam: present(b['bureauCnam']) ? String(b['bureauCnam']).trim() : p.bureauCnam, annee: (b['annee'] as number) ?? p.annee, numeroOrdre: (b['numeroOrdre'] as number) ?? p.numeroOrdre };
    if (codeDejaPris(apres, p.id)) return probleme(409, 'CODE_PEC_DEJA_UTILISE');
    p.bureauCnam = apres.bureauCnam;
    p.annee = apres.annee;
    p.numeroOrdre = apres.numeroOrdre;
    if (b['qualite'] !== undefined) p.qualite = (b['qualite'] as QualitePec | null) ?? null;
    if (b['affiliationRacine'] !== undefined) p.affiliationRacine = texteOuNul(b['affiliationRacine']);
    if (b['affiliationCle'] !== undefined) p.affiliationCle = texteOuNul(b['affiliationCle']);
    if (b['nomAssure'] !== undefined) p.nomAssure = texteOuNul(b['nomAssure']);
    if (present(b['nbPrescrites'])) p.nbPrescrites = b['nbPrescrites'] as number;
    if (b['tarifCnamMillimes'] !== undefined) p.tarifCnamMillimes = (b['tarifCnamMillimes'] as number | null) ?? null;
    if (b['frequenceParSemaine'] !== undefined) p.frequenceParSemaine = (b['frequenceParSemaine'] as number | null) ?? null;
    if (b['referenceOrdonnance'] !== undefined) p.referenceOrdonnance = texteOuNul(b['referenceOrdonnance']);
    if (present(b['responsableId'])) p.responsableId = b['responsableId'] as string;
    p.version += 1;
    ctx.auditer('UPDATE_PEC', 'PEC', p.patientId);
    return ok(versPec(p));
  }

  if (req.method !== 'POST') return null;
  if (verrouillee(p)) return probleme(409, 'PEC_VERROUILLEE');

  if (op === '/accord') {
    const a = b as unknown as AccordRequest;
    if (!DECISIONS_ACCORD.includes(a.decision)) return probleme(400, 'VALIDATION_ERROR', [e('decision', 'INVALID')]);
    if (a.decision === 'ACCORDEE') {
      if (!present(a.nbAutorisees)) return probleme(400, 'VALIDATION_ERROR', [e('nbAutorisees', 'REQUIRED')]);
      if (!Number.isInteger(a.nbAutorisees) || a.nbAutorisees! < 1 || a.nbAutorisees! > 200) return probleme(400, 'VALIDATION_ERROR', [e('nbAutorisees', 'OUT_OF_RANGE')]);
    }
    if (a.version !== p.version) return probleme(409, 'VERSION_CONFLICT');
    if (a.decision === 'ACCORDEE') {
      p.nbAutorisees = a.nbAutorisees!;
      p.statutAccord = p.nbAutorisees < p.nbPrescrites ? 'REDUITE' : 'ACCORDEE';
    } else {
      p.nbAutorisees = 0;
      p.statutAccord = a.decision;
    }
    // Un accord enregistré ou corrigé ne touche JAMAIS aux séances déjà rattachées (pas de recalcul de hors accord).
    p.version += 1;
    ctx.auditer('UPDATE_PEC', 'PEC', p.patientId);
    return ok(versPec(p));
  }

  if (b['version'] !== p.version) return probleme(409, 'VERSION_CONFLICT');
  if (op === '/confirmation') {
    if (p.statutCycle !== 'BROUILLON') return probleme(409, 'TRANSITION_INTERDITE');
    if (p.statutAccord === 'REFUSEE') return probleme(409, 'PEC_REFUSEE');
    const m2 = manquants(p);
    if (m2.length) return probleme(409, 'PEC_INCOMPLETE', undefined, { champsManquants: m2 });
    p.statutCycle = 'CONFIRMEE';
  } else if (op === '/reouverture') {
    if (p.statutCycle !== 'CONFIRMEE') return probleme(409, 'TRANSITION_INTERDITE');
    if (facturePecActive(p.id)) return probleme(409, 'PEC_FACTUREE'); // S6b T4 : avoir d'abord
    p.statutCycle = 'BROUILLON';
  } else return null;
  p.version += 1;
  ctx.auditer('UPDATE_PEC', 'PEC', p.patientId);
  return ok(versPec(p));
}
