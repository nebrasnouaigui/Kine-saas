import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  ChangerStatut, FiltreAgenda, ModifierRendezVous, ProblemeConflits, RendezVous, SerieCreation, SerieCreee, SerieRequest, SimulationSerie,
  StatutRendezVous,
} from '../../core/api/agenda.models';
import { problemeDe } from '../../core/api/erreur.util';
import { API } from '../../core/auth/auth.service';

/** Codes d'erreur de premier niveau que les écrans de l'agenda savent traduire (error.<code>). */
export const CODES_ERREUR_AGENDA: readonly string[] = [
  'VALIDATION_ERROR', 'ACCES_REFUSE', 'RESSOURCE_INTROUVABLE', 'VERSION_CONFLICT', 'CRENEAU_OCCUPE', 'CSRF_INVALIDE', 'NON_AUTHENTIFIE',
];

/** Renvoie le problème si c'est un 409 CRENEAU_OCCUPE, sinon null. */
export function conflitsDe(err: unknown): ProblemeConflits | null {
  const p = problemeDe(err);
  return p?.code === 'CRENEAU_OCCUPE' ? (p as ProblemeConflits) : null;
}

/** Client HTTP du contrat S3 (openapi v0.5.0, tag agenda). Aucune donnée n'est conservée localement. */
@Injectable({ providedIn: 'root' })
export class AgendaService {
  private readonly http = inject(HttpClient);

  lister(f: FiltreAgenda): Observable<RendezVous[]> {
    let params = new HttpParams().set('from', f.from).set('to', f.to);
    if (f.praticienId) params = params.set('praticienId', f.praticienId);
    return this.http.get<RendezVous[]>(`${API}/rendez-vous`, { params });
  }

  /** Simulation : n'écrit rien (conflits calculés par praticien sur la durée réelle). */
  simuler(body: SerieRequest): Observable<SimulationSerie> {
    return this.http.post<SimulationSerie>(`${API}/series/simulation`, body);
  }

  creerSerie(body: SerieCreation): Observable<SerieCreee> {
    return this.http.post<SerieCreee>(`${API}/series`, body);
  }

  /** Déplacer, changer la durée seule ou réaffecter UN rendez-vous : au moins un champ parmi debut, dureeMinutes, praticienId. */
  modifier(id: string, body: ModifierRendezVous): Observable<RendezVous> {
    return this.http.patch<RendezVous>(`${API}/rendez-vous/${encodeURIComponent(id)}`, body);
  }

  changerStatut(id: string, statut: StatutRendezVous, version: number): Observable<RendezVous> {
    const body: ChangerStatut = { statut, version };
    return this.http.put<RendezVous>(`${API}/rendez-vous/${encodeURIComponent(id)}/statut`, body);
  }
}
