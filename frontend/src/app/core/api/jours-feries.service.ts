import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API } from '../auth/auth.service';
import { JourFerie, JourFerieEcriture } from './agenda.models';

/** Client HTTP des jours fériés du cabinet (openapi v0.7.0, tag cabinet). Aucune donnée n'est conservée localement. */
@Injectable({ providedIn: 'root' })
export class JoursFeriesService {
  private readonly http = inject(HttpClient);

  /** Lecture (AGENDA_LIRE) : jours fériés entre deux dates incluses (écart au plus 366 jours), triés par date. */
  lister(from: string, to: string): Observable<JourFerie[]> {
    return this.http.get<JourFerie[]>(`${API}/cabinet/jours-feries`, { params: new HttpParams().set('from', from).set('to', to) });
  }

  /** Écriture (CABINET_PARAMETRER) : 201, ou 409 JOUR_FERIE_DEJA_EXISTANT. */
  creer(corps: JourFerieEcriture): Observable<JourFerie> {
    return this.http.post<JourFerie>(`${API}/cabinet/jours-feries`, corps);
  }

  /** Suppression physique (CABINET_PARAMETRER), sans effet sur les séries ni rendez-vous existants. */
  supprimer(id: string): Observable<void> {
    return this.http.delete<void>(`${API}/cabinet/jours-feries/${encodeURIComponent(id)}`);
  }
}
