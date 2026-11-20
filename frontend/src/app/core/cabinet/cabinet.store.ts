import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, finalize, tap } from 'rxjs';
import { ParametresCabinet } from '../api/agenda.models';
import { API } from '../auth/auth.service';
import { FUSEAU_PAR_DEFAUT } from '../i18n/dates-cabinet';

export const DUREE_DEFAUT_INITIALE = 30;

/**
 * Paramètres du cabinet utiles à l'affichage (E-7) : fuseau (lecture seule) et durée de séance par défaut.
 * Chargé après la connexion (GET /cabinet/parametres, permission AGENDA_LIRE) ; en mémoire seulement, vidé à la déconnexion.
 */
@Injectable({ providedIn: 'root' })
export class CabinetStore {
  private readonly http = inject(HttpClient);
  private enCours = false;

  readonly fuseau = signal(FUSEAU_PAR_DEFAUT);
  readonly dureeSeanceDefautMinutes = signal(DUREE_DEFAUT_INITIALE);
  readonly charge = signal(false);

  /** Idempotent : sans effet si déjà chargé ou en cours de chargement ; une erreur autorise un nouvel essai. */
  charger(): void {
    if (this.charge() || this.enCours) return;
    this.enCours = true;
    this.http
      .get<ParametresCabinet>(`${API}/cabinet/parametres`)
      .pipe(finalize(() => (this.enCours = false)))
      .subscribe({ next: (p) => this.appliquer(p), error: () => undefined });
  }

  appliquer(p: ParametresCabinet): void {
    this.fuseau.set(p.fuseau || FUSEAU_PAR_DEFAUT);
    this.dureeSeanceDefautMinutes.set(p.dureeSeanceDefautMinutes);
    this.charge.set(true);
  }

  /** PATCH (permission CABINET_PARAMETRER) : sans effet rétroactif sur les séries existantes (côté serveur). */
  modifierDuree(dureeSeanceDefautMinutes: number): Observable<ParametresCabinet> {
    return this.http
      .patch<ParametresCabinet>(`${API}/cabinet/parametres`, { dureeSeanceDefautMinutes })
      .pipe(tap((p) => this.appliquer(p)));
  }

  vider(): void {
    this.fuseau.set(FUSEAU_PAR_DEFAUT);
    this.dureeSeanceDefautMinutes.set(DUREE_DEFAUT_INITIALE);
    this.charge.set(false);
  }
}
