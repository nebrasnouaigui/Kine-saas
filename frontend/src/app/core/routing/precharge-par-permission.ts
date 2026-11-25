import { Injectable, InjectionToken, inject } from '@angular/core';
import { PreloadingStrategy, Route } from '@angular/router';
import { Observable, defer, of, switchMap } from 'rxjs';
import { AuthService } from '../auth/auth.service';

/** Planifie une tâche quand le navigateur est inactif (repli : délai court). Remplaçable dans les tests. */
export const PLANIFIER_IDLE = new InjectionToken<(tache: () => void) => void>('PLANIFIER_IDLE', {
  providedIn: 'root',
  factory: () => (tache) => {
    if (typeof requestIdleCallback === 'function') requestIdleCallback(() => tache(), { timeout: 5000 });
    else setTimeout(tache, 2000);
  },
});

/**
 * Précharge, une fois l'utilisateur connecté et le navigateur inactif, les destinations de navigation que SES permissions autorisent.
 * Jamais une route refusée ; jamais avant la connexion (rien d'inutile à l'écran de connexion) ni avec un mot de passe temporaire non changé ;
 * jamais les routes à paramètre (détails, formulaires) : seules les destinations des menus, pour que le toucher suivant soit instantané.
 * Le routeur rejoue la stratégie à chaque navigation : la première après la connexion déclenche le préchargement.
 * Aucun poids n'est ajouté au démarrage : les chunks restent paresseux, ils sont seulement demandés plus tôt (désactivé si le navigateur est en mode économie de données).
 */
@Injectable({ providedIn: 'root' })
export class PrechargementParPermission implements PreloadingStrategy {
  private readonly auth = inject(AuthService);
  private readonly idle = inject(PLANIFIER_IDLE);

  preload(route: Route, charger: () => Observable<unknown>): Observable<unknown> {
    if (!this.autorise(route) || this.economiseDonnees()) return of(null);
    return defer(() => new Promise<void>((fin) => this.idle(fin))).pipe(switchMap(() => charger()));
  }

  private autorise(route: Route): boolean {
    const moi = this.auth.moi();
    if (!moi || moi.doitChangerMotDePasse) return false;
    if ((route.path ?? '').includes(':')) return false;
    if (route.data?.['preload'] === false) return false; // ex. catalogue /ui : jamais téléchargé d'avance
    const requise = route.data?.['permission'] as string | undefined;
    return !requise || this.auth.a(requise);
  }

  private economiseDonnees(): boolean {
    return (globalThis.navigator as { connection?: { saveData?: boolean } } | undefined)?.connection?.saveData === true;
  }
}
