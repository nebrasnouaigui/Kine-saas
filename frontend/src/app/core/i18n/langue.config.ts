import { InjectionToken } from '@angular/core';
import { environment } from '../../../environments/environment';

/** Drapeau d'exposition de l'interface arabe (désactivé tant que ar.json contient des TODO_AR). */
export const ARABE_ACTIF = new InjectionToken<boolean>('ARABE_ACTIF', {
  providedIn: 'root',
  factory: () => environment.arabeActif,
});
