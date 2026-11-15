import { Routes } from '@angular/router';
import { authGuard } from './core/auth/auth.guard';
import { permissionGuard } from './core/auth/permission.guard';

export const routes: Routes = [
  { path: 'connexion', loadComponent: () => import('./features/auth/connexion.component').then((m) => m.ConnexionComponent) },
  {
    path: '',
    canActivate: [authGuard],
    runGuardsAndResolvers: 'always',
    loadComponent: () => import('./core/layout/shell.component').then((m) => m.ShellComponent),
    children: [
      { path: '', pathMatch: 'full', loadComponent: () => import('./core/layout/accueil.component').then((m) => m.AccueilComponent) },
      {
        path: 'changer-mot-de-passe',
        loadComponent: () => import('./features/auth/changer-mot-de-passe.component').then((m) => m.ChangerMotDePasseComponent),
      },
      {
        path: 'utilisateurs',
        canActivate: [permissionGuard],
        data: { permission: 'UTILISATEUR_GERER' },
        loadComponent: () => import('./features/utilisateurs/utilisateurs-liste.component').then((m) => m.UtilisateursListeComponent),
      },
      {
        path: 'audit',
        canActivate: [permissionGuard],
        data: { permission: 'AUDIT_LIRE' },
        loadComponent: () => import('./features/audit/audit-journal.component').then((m) => m.AuditJournalComponent),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
