import { HttpEvent } from '@angular/common/http';
import { Observable } from 'rxjs';
import { parametresMock, viderAgenda } from './mock-agenda';
import { paiementsMock } from './mock-encaissement';
import { pecs, rdvs, series } from './mock-etat';
import { ok, probleme } from './mock-http';
import { ContexteMock, nombrePatientsMock, viderPatients } from './mock-patients';
import { EtapePremiersPas, PremiersPas } from './premiers-pas.models';

// Mock du contrat S-UI-4a (openapi 0.11.0), calqué sur le serveur livré : avancement DÉRIVÉ de l'état des autres mocks à chaque lecture,
// seul le masquage est mémorisé (par utilisateur). Importé uniquement par le mock : absent du build de production. DONNÉES FICTIVES.

interface Preference {
  masquee: boolean;
  finAffichee: boolean;
}
const preferences = new Map<string, Preference>();

export function reinitialiserPremiersPas(): void {
  preferences.clear();
}

/** Nouveau cabinet (aucune donnée, pas de tarif par défaut) : pour voir l'onboarding en démonstration (adresse `?mock=vide`). */
export function viderCabinetMock(): void {
  viderPatients();
  viderAgenda();
  pecs.length = 0;
}

/** Ordre fixe du serveur ; le droit et l'écran de chaque étape. */
const ETAPES: { code: EtapePremiersPas['code']; droit: string; lien: string; fait: () => boolean }[] = [
  { code: 'TARIF_DUREE', droit: 'CABINET_PARAMETRER', lien: '/parametres', fait: () => parametresMock().tarifSeanceDefautMillimes != null },
  { code: 'PREMIER_PATIENT', droit: 'PATIENT_ECRIRE', lien: '/patients/nouveau', fait: () => nombrePatientsMock() > 0 },
  { code: 'PREMIERE_PLANIFICATION', droit: 'AGENDA_ECRIRE', lien: '/agenda', fait: () => series.length > 0 || rdvs.some((r) => r.statut === 'PLANIFIE' || r.statut === 'EFFECTUE') },
  { code: 'PREMIERE_PEC', droit: 'PRISE_EN_CHARGE_ECRIRE', lien: '/patients', fait: () => pecs.length > 0 },
  { code: 'PREMIER_ENCAISSEMENT', droit: 'ENCAISSER', lien: '/agenda', fait: () => paiementsMock.some((p) => p.type === 'PAIEMENT') },
];

export function traiterPremiersPas(ctx: ContexteMock): Observable<HttpEvent<unknown>> | null {
  const { req, path, moi } = ctx;
  if (path !== '/moi/premiers-pas' && path !== '/moi/premiers-pas/masquage') return null;
  const peut = (droit: string) => moi.permissions.includes(droit as (typeof moi.permissions)[number]);
  const preference = (): Preference => {
    let p = preferences.get(moi.id);
    if (!p) preferences.set(moi.id, (p = { masquee: false, finAffichee: false }));
    return p;
  };

  if (path === '/moi/premiers-pas' && req.method === 'GET') {
    // L'étape PEC n'existe pas sans le droit de créer une PEC (secrétaire : total 4) ; un autre droit manquant garde l'étape, sans lien.
    const etapes: EtapePremiersPas[] = ETAPES.filter((e) => e.code !== 'PREMIERE_PEC' || peut(e.droit)).map((e) => ({
      code: e.code, fait: e.fait(), droitRequis: e.droit, lienFront: peut(e.droit) ? e.lien : null,
    }));
    const faites = etapes.filter((e) => e.fait).length;
    const p = preference();
    let masquee = p.masquee;
    if (etapes.length > 0 && faites === etapes.length) {
      if (p.finAffichee) masquee = true;
      else p.finAffichee = true;
    } else p.finAffichee = false;
    const vue: PremiersPas = { etapes, faites, total: etapes.length, masquee };
    return ok(vue);
  }
  if (path === '/moi/premiers-pas/masquage' && req.method === 'PUT') {
    const corps = req.body as { masquee?: unknown } | null;
    if (typeof corps?.masquee !== 'boolean') return probleme(400, 'VALIDATION_ERROR', [{ field: 'masquee', code: 'REQUIRED', params: {} }]);
    const p = preference();
    p.masquee = corps.masquee;
    if (!corps.masquee) p.finAffichee = false;
    return ok({ masquee: p.masquee });
  }
  return null;
}
