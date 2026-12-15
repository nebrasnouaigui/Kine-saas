import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, catchError, finalize, of, tap, throwError } from 'rxjs';
import { ChangerMotDePasse, Moi, Permission } from '../api/models';

export const API = '/api/v1';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly _moi = signal<Moi | null>(null);

  private readonly _sessionExpiree = signal(false);

  readonly moi = this._moi.asReadonly();
  /** Vrai après un 401 hors connexion : l'écran de connexion explique que la session a expiré (en mémoire seulement). */
  readonly sessionExpiree = this._sessionExpiree.asReadonly();
  readonly connecte = computed(() => this._moi() !== null);
  readonly permissions = computed(() => new Set<string>(this._moi()?.permissions ?? []));

  a(permission: Permission | (string & {})): boolean {
    return this.permissions().has(permission);
  }

  login(email: string, motDePasse: string): Observable<Moi> {
    return this.http
      .post<Moi>(`${API}/auth/login`, { email, motDePasse })
      .pipe(
      tap((moi) => {
        this._moi.set(moi);
        this._sessionExpiree.set(false);
      }),
    );
  }

  logout(): Observable<void> {
    return this.http.post<void>(`${API}/auth/logout`, {}).pipe(finalize(() => this._moi.set(null)));
  }

  /** Charge /auth/me ; renvoie null si pas de session (401). */
  chargerMoi(): Observable<Moi | null> {
    return this.http.get<Moi>(`${API}/auth/me`).pipe(
      tap((moi) => this._moi.set(moi)),
      catchError((err: unknown) => {
        if (err instanceof HttpErrorResponse && err.status === 401) {
          this._moi.set(null);
          return of(null);
        }
        return throwError(() => err);
      }),
    );
  }

  changerMotDePasse(body: ChangerMotDePasse): Observable<void> {
    return this.http.put<void>(`${API}/auth/mot-de-passe`, body).pipe(
      tap(() => this._moi.update((m) => (m ? { ...m, doitChangerMotDePasse: false } : m))),
    );
  }

  /** Le serveur exige le changement du mot de passe temporaire (403 MOT_DE_PASSE_A_CHANGER). */
  marquerMotDePasseAChanger(): void {
    this._moi.update((m) => (m ? { ...m, doitChangerMotDePasse: true } : m));
  }

  /** Appelé par l'intercepteur sur un 401 d'une API protégée, avant le retour à /connexion. */
  signalerSessionExpiree(): void {
    this._sessionExpiree.set(true);
  }

  /** Purge locale (utilisé par l'intercepteur 401). */
  purger(): void {
    this._moi.set(null);
  }
}
