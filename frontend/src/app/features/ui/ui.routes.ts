import { Routes } from '@angular/router';
import { CatalogueComponent } from './catalogue.component';
import { catalogueGuard } from './catalogue.guard';

/**
 * Routes du catalogue `/ui` (S-UI-1b), chargées à la demande : ni la garde ni les composants n'alourdissent le bundle initial.
 * Le composant est importé statiquement dans CE chunk paresseux (et non par un second `import()`) : un point d'entrée paresseux sans ngx-translate
 * fait éclater le chunk commun du bundle initial et l'alourdit (mesuré : +809 octets).
 */
export const UI_ROUTES: Routes = [{ path: '', canActivate: [catalogueGuard], component: CatalogueComponent }];
