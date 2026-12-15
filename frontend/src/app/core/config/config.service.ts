import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, catchError, of, tap } from 'rxjs';
import { ConfigPublique } from '../api/models';

export const API_CONFIG = '/api/v1/config';

/**
 * Configuration publique du déploiement (GET /config, sans authentification).
 * Appelée au démarrage, avant /auth/me : elle pose aussi le cookie XSRF-TOKEN.
 * En cas d'échec, on suppose des données fictives (le bandeau est un garde-fou : échec visible).
 */
@Injectable({ providedIn: 'root' })
export class ConfigService {
  private readonly http = inject(HttpClient);
  private readonly _config = signal<ConfigPublique | null>(null);

  readonly config = this._config.asReadonly();
  readonly donneesFictives = computed(() => this._config()?.donneesFictives ?? true);

  charger(): Observable<ConfigPublique> {
    return this.http.get<ConfigPublique>(API_CONFIG).pipe(
      tap((c) => this._config.set(c)),
      catchError(() => {
        const repli: ConfigPublique = { environnement: 'N/A', donneesFictives: true };
        this._config.set(repli);
        return of(repli);
      }),
    );
  }
}
