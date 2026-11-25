import { inject } from '@angular/core';
import { Router, UrlTree } from '@angular/router';
import { ConfigService } from '../../core/config/config.service';

/** Environnements où le catalogue `/ui` existe. En production, la route est refusée comme une route inconnue. */
export const ENVIRONNEMENTS_CATALOGUE: readonly string[] = ['DEV', 'DEMO'];

/**
 * Le catalogue de composants n'existe pas en production (U1b.8). Décision par l'environnement annoncé par le serveur (`GET /config`),
 * PAS par `donneesFictives` (vrai par défaut quand `/config` échoue). Tant que la configuration n'est pas chargée : refusé.
 */
export const catalogueGuard = (): boolean | UrlTree => {
  const environnement = inject(ConfigService).config()?.environnement;
  return environnement && ENVIRONNEMENTS_CATALOGUE.includes(environnement) ? true : inject(Router).parseUrl('/');
};
