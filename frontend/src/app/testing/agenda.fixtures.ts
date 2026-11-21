import { JourFerie, PraticienResume, RendezVous } from '../core/api/agenda.models';
import { ID_P1, resume } from './patients.fixtures';

// Données de test FICTIVES de l'agenda. Fuseau des tests : Africa/Tunis (UTC+1 toute l'année) : 09:00 locale = 08:00Z.
export const ID_PRATICIEN_1 = '10000000-0000-4000-8000-000000000001';
export const ID_PRATICIEN_2 = '10000000-0000-4000-8000-0000000000a2';
export const PRATICIEN_1: PraticienResume = { id: ID_PRATICIEN_1, nom: 'Démo', prenom: 'Kiné' };
export const PRATICIEN_2: PraticienResume = { id: ID_PRATICIEN_2, nom: 'Exemple', prenom: 'Sonia' };

export const LUNDI = '2026-12-07';
export const URL_RDV = (r: { url: string }): boolean => r.url === '/api/v1/rendez-vous';
export const URL_CABINET = '/api/v1/cabinet/parametres';
export const URL_PRATICIENS = '/api/v1/praticiens';

/** Rendez-vous à partir de l'heure LOCALE (Tunis, UTC+1) et d'une durée. */
export const rdv = (id: string, heureLocale: string, duree = 30, o: Partial<RendezVous> = {}): RendezVous => {
  const [h, m] = heureLocale.split(':').map(Number);
  const jour = (o.debut ?? `${LUNDI}T00:00:00Z`).slice(0, 10);
  const debut = Date.UTC(Number(jour.slice(0, 4)), Number(jour.slice(5, 7)) - 1, Number(jour.slice(8, 10)), h - 1, m);
  return {
    id, serieId: 's1', patient: resume({ id: ID_P1 }), praticien: PRATICIEN_1,
    debut: new Date(debut).toISOString(), fin: new Date(debut + duree * 60_000).toISOString(), dureeMinutes: duree, statut: 'PLANIFIE', horsAccord: false, version: 0, ...o,
  };
};

export const PARAMETRES = { fuseau: 'Africa/Tunis', dureeSeanceDefautMinutes: 30 };

/** S3b : URL de lecture des jours fériés du cabinet (prédicat pour HttpTestingController.match / expectOne). */
export const URL_FERIES = (r: { url: string }): boolean => r.url === '/api/v1/cabinet/jours-feries';
export const jourFerie = (jour: string, libelle = 'Férié de test', id = `ferie-${jour}`): JourFerie => ({ id, jour, libelle });
