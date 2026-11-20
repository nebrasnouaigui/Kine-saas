import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

/** Route data : { permission: 'AUDIT_LIRE' }. Confort d'affichage ; la sécurité réelle est côté serveur. */
export const permissionGuard: CanActivateFn = (route) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const requise = route.data['permission'] as string | undefined;
  return !requise || auth.a(requise) ? true : router.createUrlTree(['/']);
};

/** Page d'arrivée après connexion : l'agenda pour qui peut le lire, sinon l'accueil (S3). */
export const accueilParDefautGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.a('AGENDA_LIRE') ? inject(Router).createUrlTree(['/agenda']) : true;
};
