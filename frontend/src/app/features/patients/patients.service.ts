import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { problemeDe } from '../../core/api/erreur.util';
import {
  Consentement, PagePatientResume, Patient, PatientEcriture, PatientModification, PatientsRecherche, ProblemeDoublon,
  VERSION_TEXTE_CONSENTEMENT,
} from '../../core/api/patient.models';
import { API } from '../../core/auth/auth.service';

/** Codes d'erreur de premier niveau que les écrans patient savent traduire (error.<code>). */
export const CODES_ERREUR_PATIENT: readonly string[] = [
  'VALIDATION_ERROR', 'ACCES_REFUSE', 'RESSOURCE_INTROUVABLE', 'VERSION_CONFLICT', 'DOUBLON_PATIENT', 'CONSENTEMENT_DEJA_ACTIF', 'CSRF_INVALIDE', 'NON_AUTHENTIFIE',
];

/** Renvoie le problème si c'est un 409 DOUBLON_PATIENT, sinon null. */
export function doublonDe(err: unknown): ProblemeDoublon | null {
  const p = problemeDe(err);
  return p?.code === 'DOUBLON_PATIENT' ? (p as ProblemeDoublon) : null;
}

/** Client HTTP du contrat S2 (openapi v0.5.0). Aucune donnée n'est mise en cache ni stockée localement. */
@Injectable({ providedIn: 'root' })
export class PatientsService {
  private readonly http = inject(HttpClient);

  rechercher(f: PatientsRecherche): Observable<PagePatientResume> {
    let params = new HttpParams().set('page', f.page).set('size', f.size);
    const q = f.q?.trim();
    if (q) params = params.set('q', q);
    return this.http.get<PagePatientResume>(`${API}/patients`, { params });
  }

  lire(id: string): Observable<Patient> {
    return this.http.get<Patient>(`${API}/patients/${encodeURIComponent(id)}`);
  }

  creer(body: PatientEcriture, confirmerDoublon = false): Observable<Patient> {
    return this.http.post<Patient>(`${API}/patients`, body, { params: this.paramsDoublon(confirmerDoublon) });
  }

  modifier(id: string, body: PatientModification, confirmerDoublon = false): Observable<Patient> {
    return this.http.put<Patient>(`${API}/patients/${encodeURIComponent(id)}`, body, { params: this.paramsDoublon(confirmerDoublon) });
  }

  donnerConsentement(id: string, versionTexte: string = VERSION_TEXTE_CONSENTEMENT): Observable<Consentement> {
    return this.http.post<Consentement>(`${API}/patients/${encodeURIComponent(id)}/consentements`, { versionTexte });
  }

  retirerConsentement(id: string): Observable<void> {
    return this.http.delete<void>(`${API}/patients/${encodeURIComponent(id)}/consentements/courant`);
  }

  private paramsDoublon(confirmer: boolean): HttpParams {
    return confirmer ? new HttpParams().set('confirmerDoublon', true) : new HttpParams();
  }
}
