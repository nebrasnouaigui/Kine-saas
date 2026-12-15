import { Routes } from '@angular/router';
import { CaisseJourComponent } from './caisse-jour.component';

/**
 * Routes d'encaissement (reçu, détail d'un encaissement, caisse du jour, impayés), REGROUPÉES dans un chunk paresseux (S7a, D-153 : le bundle initial est à marge nulle ;
 * quatre entrées de route deviennent une seule dans `app.routes.ts`, qui compense l'entrée des déclarations). URLs, titres et composants inchangés ; la garde `permissionGuard` (ENCAISSER) est posée UNE fois sur l'entrée de groupe de `app.routes.ts` (importer la garde ici ferait éclater un chunk de 310 octets dans le bundle initial).
 */
export const ENCAISSEMENT_ROUTES: Routes = [
  {
    path: 'recus/:id',
    title: 'titre.recu',
    loadComponent: () => import('./recu-imprimable.component').then((m) => m.RecuImprimableComponent),
  },
  {
    path: 'encaissements/:id',
    title: 'titre.encaissement',
    loadComponent: () => import('./encaissement-detail.component').then((m) => m.EncaissementDetailComponent),
  },
  {
    path: 'caisse',
    title: 'titre.caisse',
    component: CaisseJourComponent, // importé statiquement : un point d'entrée paresseux sans ngx-translate fait éclater le chunk commun du bundle initial (cf. ui.routes.ts)
  },
  {
    path: 'impayes',
    title: 'titre.impayes',
    loadComponent: () => import('./impayes-liste.component').then((m) => m.ImpayesListeComponent),
  },
];
