import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { tap } from 'rxjs';
import { problemeDe } from '../api/erreur.util';
import { AuthService } from './auth.service';
import { CHEMIN_CHANGER_MDP } from './auth.guard';

/**
 * - 401 hors connexion et /auth/me : purge de l'état et retour à /connexion (S1 critère 5).
 * - 403 MOT_DE_PASSE_A_CHANGER : redirection vers /changer-mot-de-passe.
 * - 403 CSRF_INVALIDE : recharge l'état de session (le cookie est reposé par la réponse) ;
 *   si la session a disparu, retour à /connexion.
 * Le 429 du login (corps non problem+json) est traité par l'écran de connexion.
 */
export const erreurInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const ignore = req.url.endsWith('/auth/login') || req.url.endsWith('/auth/me');
  return next(req).pipe(
    tap({
      error: (err: unknown) => {
        if (!(err instanceof HttpErrorResponse)) return;
        if (err.status === 401 && !ignore) {
          auth.purger();
          auth.signalerSessionExpiree();
          void router.navigate(['/connexion']);
        } else if (err.status === 403) {
          const code = problemeDe(err)?.code;
          if (code === 'MOT_DE_PASSE_A_CHANGER') {
            auth.marquerMotDePasseAChanger();
            if (!router.url.startsWith(CHEMIN_CHANGER_MDP)) void router.navigate([CHEMIN_CHANGER_MDP]);
          } else if (code === 'CSRF_INVALIDE') {
            auth.chargerMoi().subscribe({
              next: (moi) => {
                if (!moi) void router.navigate(['/connexion']);
              },
              error: () => undefined,
            });
          }
        }
      },
    }),
  );
};
