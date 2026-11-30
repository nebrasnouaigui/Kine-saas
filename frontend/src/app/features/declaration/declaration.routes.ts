import { inject } from '@angular/core';
import { CanActivateFn, Router, Routes } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { ADeclarerPageComponent } from './a-declarer-page.component';
import { DeclarationDetailComponent } from './declaration-detail.component';
import { DeclarationImprimableComponent } from './declaration-imprimable.component';
import { DeclarationsListeComponent } from './declarations-liste.component';
import { FacturesLotImprimablesComponent } from './factures-lot-imprimables.component';
import { MemoiresLotImprimablesComponent } from './memoires-lot-imprimables.component';

/**
 * Garde des lots d'impression (permission du DOCUMENT dans `data.permission`). Volontairement LOCALE : importer `permissionGuard` ici le ferait sortir du bundle initial dans un chunk
 * partagé (+310 octets initiaux, marge nulle, D-153). Même comportement : page « accès réservé » ; le serveur reste la vraie barrière (403).
 */
export const gardeDocumentDeclaration: CanActivateFn = (route) => inject(AuthService).a(route.data['permission'] as string) || inject(Router).createUrlTree(['/acces-refuse']);

/**
 * Routes de la déclaration CNAM (S7a), UN seul chunk paresseux : les composants sont importés statiquement ICI (un second `import()` par écran multiplierait les chunks).
 * La permission DECLARATION_GERER est portée par `permissionGuard` sur la route parente (app.routes.ts) ET par le serveur (la vraie barrière).
 * `a-declarer` AVANT `:id` : « a-declarer » n'est pas un identifiant.
 */
export const DECLARATION_ROUTES: Routes = [
  { path: '', title: 'titre.declarations', component: DeclarationsListeComponent },
  { path: 'a-declarer', title: 'titre.aDeclarer', component: ADeclarerPageComponent },
  { path: ':id', title: 'titre.declaration', component: DeclarationDetailComponent },
  { path: ':id/imprimer', title: 'titre.declarationImprimer', component: DeclarationImprimableComponent },
  // Les lots d'impression exigent AUSSI la permission du document (le serveur répond 403 sinon, c'est la vraie barrière).
  { path: ':id/factures-imprimables', title: 'titre.facturesDeclaration', canActivate: [gardeDocumentDeclaration], data: { permission: 'FACTURE_PEC_GERER' }, component: FacturesLotImprimablesComponent },
  { path: ':id/memoires-imprimables', title: 'titre.memoiresDeclaration', canActivate: [gardeDocumentDeclaration], data: { permission: 'MEMOIRE_SEANCES_LIRE' }, component: MemoiresLotImprimablesComponent },
];
