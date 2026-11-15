import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { map, of } from 'rxjs';
import { AuthService } from './auth.service';

export const CHEMIN_CHANGER_MDP = '/changer-mot-de-passe';

/** Connecté requis ; mot de passe temporaire => changement forcé (S1 critère 3). */
export const authGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const decider = () => {
    const moi = auth.moi();
    if (!moi) return router.createUrlTree(['/connexion']);
    if (moi.doitChangerMotDePasse && !state.url.startsWith(CHEMIN_CHANGER_MDP)) {
      return router.createUrlTree([CHEMIN_CHANGER_MDP]);
    }
    return true;
  };
  return auth.moi() ? of(decider()) : auth.chargerMoi().pipe(map(decider));
};
