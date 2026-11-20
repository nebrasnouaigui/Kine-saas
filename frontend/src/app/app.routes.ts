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
        path: 'patients',
        canActivate: [permissionGuard],
        data: { permission: 'PATIENT_LIRE' },
        loadComponent: () => import('./features/patients/patients-liste.component').then((m) => m.PatientsListeComponent),
      },
      {
        path: 'patients/nouveau',
        canActivate: [permissionGuard],
        data: { permission: 'PATIENT_ECRIRE' },
        loadComponent: () => import('./features/patients/patient-formulaire.component').then((m) => m.PatientFormulaireComponent),
      },
      {
        path: 'patients/:id/modifier',
        canActivate: [permissionGuard],
        data: { permission: 'PATIENT_ECRIRE' },
        loadComponent: () => import('./features/patients/patient-formulaire.component').then((m) => m.PatientFormulaireComponent),
      },
      {
        path: 'patients/:id',
        canActivate: [permissionGuard],
        data: { permission: 'PATIENT_LIRE' },
        loadComponent: () => import('./features/patients/patient-detail.component').then((m) => m.PatientDetailComponent),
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
