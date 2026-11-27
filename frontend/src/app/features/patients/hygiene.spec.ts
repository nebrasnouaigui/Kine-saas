import { readFileSync, readdirSync, statSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { CHAMPS_MANQUANTS_CONNUS, TYPES_ASSURE, TYPES_PIECE } from '../../core/api/patient.models';
import { MENU } from '../../core/layout/shell.component';
import { QUALITES_PEC, STATUTS_ACCORD, STATUTS_CYCLE } from '../../core/api/pec.models';
import { AUDIT_ACTIONS, TYPES_RESSOURCE } from '../../core/api/models';
import { CODES_ERREUR_PEC } from '../prise-en-charge/erreurs-pec';

const racine = resolve(process.cwd(), 'src/app');
const fichiers = (dir: string): string[] =>
  readdirSync(dir).flatMap((n) => {
    const p = join(dir, n);
    return statSync(p).isDirectory() ? fichiers(p) : [p];
  });
const sources = fichiers(racine).filter((f) => f.endsWith('.ts') && !f.endsWith('.spec.ts') && !f.includes('testing'));
const fr = JSON.parse(readFileSync(resolve(process.cwd(), 'public/i18n/fr.json'), 'utf8')) as Record<string, unknown>;
const existe = (cle: string): boolean => cle.split('.').reduce<unknown>((o, k) => (o && typeof o === 'object' ? (o as Record<string, unknown>)[k] : undefined), fr) !== undefined;

describe('hygiène du code front (données de santé, i18n, RTL)', () => {
  it('aucun console.* ni localStorage/sessionStorage hors du service de langue', () => {
    for (const f of sources) {
      const s = readFileSync(f, 'utf8');
      expect(s, f).not.toMatch(/\bconsole\s*\./);
      if (!f.endsWith('i18n.service.ts')) expect(s, f).not.toMatch(/\b(localStorage|sessionStorage)\b/);
    }
  });

  it('aucune propriété CSS physique (left/right) : propriétés logiques seulement', () => {
    for (const f of sources) {
      const s = readFileSync(f, 'utf8');
      expect(s, f).not.toMatch(/\b(margin|padding|border)-(left|right)\b|text-align:\s*(left|right)|[^-\w](left|right)\s*:\s*[\d.]/);
    }
  });

  it('<main> unique par page : seulement le shell et la page de connexion (routes distinctes)', () => {
    const avecMain = sources.filter((f) => /<main[\s>]/.test(readFileSync(f, 'utf8')));
    expect(avecMain.map((f) => f.replace(/\\/g, '/').split('/').pop()).sort()).toEqual(['connexion.component.ts', 'shell.component.ts']);
  });

  it('toutes les clés i18n littérales des écrans patients, du journal et du menu existent dans fr.json', () => {
    const concernes = sources.filter((f) => /features[\\/](patients|audit)[\\/]/.test(f));
    const manquantes: string[] = [];
    for (const f of concernes) {
      const s = readFileSync(f, 'utf8');
      for (const m of s.matchAll(/'((?:patients?|completude|consentement|doublon|audit|common|validation|error|menu|agenda|serie|statut|praticien|parametres|deplacer|duree)\.[A-Za-z_][\w.]*[A-Za-z0-9_])'/g)) {
        if (!existe(m[1])) manquantes.push(`${f.split(/[\\/]/).pop()} : ${m[1]}`);
      }
    }
    expect(manquantes).toEqual([]);
  });

  it('clés dynamiques couvertes : types de pièce et d’assuré, champs manquants, entrée de menu', () => {
    for (const t of TYPES_PIECE) expect(existe(`patient.typePiece.${t}`)).toBe(true);
    for (const t of TYPES_ASSURE) expect(existe(`patient.typeAssure.${t}`)).toBe(true);
    for (const c of CHAMPS_MANQUANTS_CONNUS) expect(existe(`completude.champ.${c}`)).toBe(true);
    for (const c of ['PIECE', 'AFFILIATION']) expect(existe(`doublon.champ.${c}`)).toBe(true);
    for (const c of ['REQUIRED', 'INVALID_LENGTH', 'INVALID_FORMAT', 'OUT_OF_RANGE', 'INVALID', 'DATE_FUTURE']) expect(existe(`validation.${c}`)).toBe(true);
    for (const c of ['VERSION_CONFLICT', 'DOUBLON_PATIENT', 'RESSOURCE_INTROUVABLE', 'ACCES_REFUSE']) expect(existe(`error.${c}`)).toBe(true);
    expect(existe('audit.patient_indisponible')).toBe(true);
    for (const e of MENU) expect(existe(e.cle)).toBe(true);
  });

  it('S3 : clés dynamiques de l’agenda couvertes (statuts, actions, erreurs, menu, champs serveur)', () => {
    for (const s of ['PLANIFIE', 'EFFECTUE', 'ABSENT', 'ANNULE', 'INCONNU']) expect(existe(`statut.${s}`)).toBe(true);
    for (const s of ['EFFECTUE', 'ABSENT', 'ANNULE', 'PLANIFIE', 'deplacer', 'duree']) expect(existe(`agenda.action.${s}`)).toBe(true);
    for (const c of ['CRENEAU_OCCUPE', 'PRATICIEN_INVALIDE', 'VERSION_CONFLICT']) expect(existe(`error.${c}`)).toBe(true);
    for (const c of ['PRATICIEN_INVALIDE', 'OUT_OF_RANGE', 'REQUIRED']) expect(existe(`validation.${c}`)).toBe(true);
    for (const k of ['agenda.message.serieCreee.une', 'agenda.message.serieCreeeSautees.une.une', 'agenda.message.misAJour', 'praticien.tous', 'parametres.duree.aide']) expect(existe(k)).toBe(true);
  });

  it('S4 : toutes les clés i18n littérales de la PEC, du sélecteur de bureau et de l’agenda existent dans fr.json', () => {
    const concernes = sources.filter((f) => /(features[\\/](prise-en-charge|agenda)|shared)[\\/]/.test(f));
    const manquantes: string[] = [];
    for (const f of concernes) {
      const s = readFileSync(f, 'utf8');
      for (const m of s.matchAll(/'((?:pec|cycle|accord|qualite|bureauCnam|avertissement|horsAccord|rattachement|error|validation|common|praticien|serie|agenda|statut|patient|audit)\.[A-Za-z_][\w.]*[A-Za-z0-9_])'/g)) {
        if (!existe(m[1])) manquantes.push(`${f.split(/[\\/]/).pop()} : ${m[1]}`);
      }
    }
    expect(manquantes).toEqual([]);
  });

  it('S4 : clés dynamiques couvertes (statuts, qualités, champs de PEC, erreurs, audit)', () => {
    for (const x of STATUTS_CYCLE) expect(existe(`cycle.${x}`), x).toBe(true);
    for (const x of STATUTS_ACCORD) expect(existe(`accord.${x}`), x).toBe(true);
    for (const x of QUALITES_PEC) expect(existe(`qualite.${x}`), x).toBe(true);
    for (const x of ['EN_ATTENTE', 'ACCORDEE', 'REFUSEE']) expect(existe(`accord.decision.${x}`), x).toBe(true);
    for (const x of CODES_ERREUR_PEC) expect(existe(`error.${x}`), x).toBe(true);
    for (const x of ['responsableId', 'bureauCnam', 'annee', 'numeroOrdre', 'qualite', 'affiliationRacine', 'affiliationCle', 'nomAssure', 'nbPrescrites', 'tarifCnamMillimes', 'frequenceParSemaine', 'referenceOrdonnance']) {
      expect(existe(`pec.champ.${x}`), x).toBe(true);
    }
    for (const a of AUDIT_ACTIONS) expect(existe(`audit.actions.${a}`), a).toBe(true);
    for (const t of TYPES_RESSOURCE) expect(existe(`audit.ressource.${t}`), t).toBe(true);
    for (const k of ['ui.comptage.seanceRestante.une', 'pec.alerteZero', 'cycle.INCONNU', 'accord.INCONNU', 'avertissement.BUREAU_CNAM_INCONNU', 'bureauCnam.inconnu']) expect(existe(k), k).toBe(true);
  });

  it('le menu Patients exige PATIENT_LIRE', () => {
    expect(MENU.find((e) => e.chemin === '/patients')).toMatchObject({ permission: 'PATIENT_LIRE', testid: 'menu-patients' });
  });

  it('le texte de consentement et la mention BROUILLON existent', () => {
    expect(existe('consentement.texte')).toBe(true);
    expect(JSON.stringify(fr)).toContain('BROUILLON');
  });
});
