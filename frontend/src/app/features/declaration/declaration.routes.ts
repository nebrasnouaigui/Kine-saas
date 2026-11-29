import { Routes } from '@angular/router';
import { ADeclarerPageComponent } from './a-declarer-page.component';
import { DeclarationDetailComponent } from './declaration-detail.component';
import { DeclarationsListeComponent } from './declarations-liste.component';

/**
 * Routes de la déclaration CNAM (S7a), UN seul chunk paresseux : les composants sont importés statiquement ICI (un second `import()` par écran multiplierait les chunks).
 * La permission DECLARATION_GERER est portée par `permissionGuard` sur la route parente (app.routes.ts) ET par le serveur (la vraie barrière).
 * `a-declarer` AVANT `:id` : « a-declarer » n'est pas un identifiant.
 */
export const DECLARATION_ROUTES: Routes = [
  { path: '', title: 'titre.declarations', component: DeclarationsListeComponent },
  { path: 'a-declarer', title: 'titre.aDeclarer', component: ADeclarerPageComponent },
  { path: ':id', title: 'titre.declaration', component: DeclarationDetailComponent },
];
