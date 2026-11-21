import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import {
  AccordRequest, DecisionAccord, PagePecResume, Pec, PecCreation, PecModification, PecPreSaisie, PecResume, RattacherSerie,
} from '../../core/api/pec.models';
import { API } from '../../core/auth/auth.service';

/** Un patient a au plus quelques PEC : une seule page suffit à la fiche patient. */
const TAILLE_LISTE = 100;

/** Client HTTP du contrat S4 (openapi v0.6.0, tag pec). Aucune donnée n'est conservée localement. */
@Injectable({ providedIn: 'root' })
export class PecService {
  private readonly http = inject(HttpClient);

  /** PEC d'un patient (résumés sans n° d'assuré) ; liste vide pour un patient hors CNAM. */
  lister(patientId: string): Observable<PecResume[]> {
    const params = new HttpParams().set('patientId', patientId).set('size', TAILLE_LISTE);
    return this.http.get<PagePecResume>(`${API}/pec`, { params }).pipe(map((p) => p.content));
  }

  preSaisie(patientId: string): Observable<PecPreSaisie> {
    return this.http.get<PecPreSaisie>(`${API}/pec/pre-saisie`, { params: new HttpParams().set('patientId', patientId) });
  }

  lire(id: string): Observable<Pec> {
    return this.http.get<Pec>(`${API}/pec/${encodeURIComponent(id)}`);
  }

  creer(body: PecCreation): Observable<Pec> {
    return this.http.post<Pec>(`${API}/pec`, body);
  }

  modifier(id: string, body: PecModification): Observable<Pec> {
    return this.http.put<Pec>(`${API}/pec/${encodeURIComponent(id)}`, body);
  }

  /** `nbAutorisees` n'est envoyé que pour ACCORDEE (ignoré sinon par le serveur). */
  enregistrerAccord(id: string, decision: DecisionAccord, nbAutorisees: number | null, version: number): Observable<Pec> {
    const body: AccordRequest = decision === 'ACCORDEE' ? { decision, nbAutorisees, version } : { decision, version };
    return this.http.post<Pec>(`${API}/pec/${encodeURIComponent(id)}/accord`, body);
  }

  /** Validation interne par le kiné (ne change pas le statut d'accord). */
  confirmer(id: string, version: number): Observable<Pec> {
    return this.http.post<Pec>(`${API}/pec/${encodeURIComponent(id)}/confirmation`, { version });
  }

  rouvrir(id: string, version: number): Observable<Pec> {
    return this.http.post<Pec>(`${API}/pec/${encodeURIComponent(id)}/reouverture`, { version });
  }

  /** Rattache les rendez-vous sans PEC d'une série (S4-19) ; `confirmer` rejoue après un 409 HORS_ACCORD_CONFIRMATION_REQUISE. */
  rattacherSerie(id: string, serieId: string, confirmer = false): Observable<Pec> {
    const body: RattacherSerie = confirmer ? { serieId, confirmerHorsAccord: true } : { serieId };
    return this.http.post<Pec>(`${API}/pec/${encodeURIComponent(id)}/rattachements`, body);
  }
}
