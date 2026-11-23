import { Routes } from '@angular/router';
import { authGuard } from './core/auth/auth.guard';
import { accueilParDefautGuard, permissionGuard } from './core/auth/permission.guard';

export const routes: Routes = [
  { path: 'connexion', loadComponent: () => import('./features/auth/connexion.component').then((m) => m.ConnexionComponent) },
  {
    path: '',
    canActivate: [authGuard],
    runGuardsAndResolvers: 'always',
    loadComponent: () => import('./core/layout/shell.component').then((m) => m.ShellComponent),
    children: [
      { path: '', pathMatch: 'full', canActivate: [accueilParDefautGuard], loadComponent: () => import('./core/layout/accueil.component').then((m) => m.AccueilComponent) },
      {
        path: 'changer-mot-de-passe',
        loadComponent: () => import('./features/auth/changer-mot-de-passe.component').then((m) => m.ChangerMotDePasseComponent),
      },
      {
        path: 'agenda',
        canActivate: [permissionGuard],
        data: { permission: 'AGENDA_LIRE' },
        loadComponent: () => import('./features/agenda/agenda-page.component').then((m) => m.AgendaPageComponent),
      },
      {
        path: 'parametres',
        canActivate: [permissionGuard],
        data: { permission: 'CABINET_PARAMETRER' },
        loadComponent: () => import('./features/cabinet/parametres.component').then((m) => m.ParametresComponent),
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
        path: 'patients/:id/pec/nouveau',
        canActivate: [permissionGuard],
        data: { permission: 'PRISE_EN_CHARGE_ECRIRE' },
        loadComponent: () => import('./features/prise-en-charge/pec-formulaire.component').then((m) => m.PecFormulaireComponent),
      },
      {
        path: 'pec/:id/modifier',
        canActivate: [permissionGuard],
        data: { permission: 'PRISE_EN_CHARGE_ECRIRE', mode: 'modification' },
        loadComponent: () => import('./features/prise-en-charge/pec-formulaire.component').then((m) => m.PecFormulaireComponent),
      },
      {
        path: 'pec/:id/memoire',
        canActivate: [permissionGuard],
        data: { permission: 'MEMOIRE_SEANCES_LIRE' },
        loadComponent: () => import('./features/memoire/memoire-seances-imprimable.component').then((m) => m.MemoireSeancesImprimableComponent),
      },
      {
        path: 'pec/:id',
        canActivate: [permissionGuard],
        data: { permission: 'PRISE_EN_CHARGE_LIRE' },
        loadComponent: () => import('./features/prise-en-charge/pec-detail.component').then((m) => m.PecDetailComponent),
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
        path: 'factures/:id',
        canActivate: [permissionGuard],
        data: { permission: 'ENCAISSER' },
        loadComponent: () => import('./features/facture/facture-imprimable.component').then((m) => m.FactureImprimableComponent),
      },
      {
        path: 'factures-pec/:id',
        canActivate: [permissionGuard],
        data: { permission: 'FACTURE_PEC_GERER' },
        loadComponent: () => import('./features/facture-pec/facture-pec-imprimable.component').then((m) => m.FacturePecImprimableComponent),
      },
      {
        path: 'recus/:id',
        canActivate: [permissionGuard],
        data: { permission: 'ENCAISSER' },
        loadComponent: () => import('./features/encaissement/recu-imprimable.component').then((m) => m.RecuImprimableComponent),
      },
      {
        path: 'encaissements/:id',
        canActivate: [permissionGuard],
        data: { permission: 'ENCAISSER' },
        loadComponent: () => import('./features/encaissement/encaissement-detail.component').then((m) => m.EncaissementDetailComponent),
      },
      {
        path: 'caisse',
        canActivate: [permissionGuard],
        data: { permission: 'ENCAISSER' },
        loadComponent: () => import('./features/encaissement/caisse-jour.component').then((m) => m.CaisseJourComponent),
      },
      {
        path: 'impayes',
        canActivate: [permissionGuard],
        data: { permission: 'ENCAISSER' },
        loadComponent: () => import('./features/encaissement/impayes-liste.component').then((m) => m.ImpayesListeComponent),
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
