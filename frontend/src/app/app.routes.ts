import { Routes } from '@angular/router';
import { authGuard } from './core/auth/auth.guard';
import { accueilParDefautGuard, permissionGuard } from './core/auth/permission.guard';

export const routes: Routes = [
  { path: 'connexion', title: 'titre.connexion', loadComponent: () => import('./features/auth/connexion.component').then((m) => m.ConnexionComponent) },
  {
    path: '',
    canActivate: [authGuard],
    runGuardsAndResolvers: 'always',
    loadComponent: () => import('./core/layout/shell.component').then((m) => m.ShellComponent),
    children: [
      { path: '', pathMatch: 'full', canActivate: [accueilParDefautGuard], loadComponent: () => import('./core/layout/accueil.component').then((m) => m.AccueilComponent) },
      // D2 : route explicite, atteinte par le lien de marque ; la garde par défaut ci-dessus reste inchangée (l'agenda reste la page d'arrivée).
      { path: 'accueil', title: 'titre.accueil', loadComponent: () => import('./core/layout/accueil.component').then((m) => m.AccueilComponent) },
      // U3a.7 : page « réservée au kiné » (le garde de permission y renvoie, à la place de la redirection silencieuse vers l'agenda).
      { path: 'acces-refuse', title: 'titre.accesRefuse', loadComponent: () => import('./features/acces/acces-refuse.component').then((m) => m.AccesRefuseComponent) },
      {
        path: 'changer-mot-de-passe',
        title: 'titre.changerMotDePasse',
        loadComponent: () => import('./features/auth/changer-mot-de-passe.component').then((m) => m.ChangerMotDePasseComponent),
      },
      {
        path: 'agenda',
        title: 'titre.agenda',
        canActivate: [permissionGuard],
        data: { permission: 'AGENDA_LIRE' },
        loadComponent: () => import('./features/agenda/agenda-page.component').then((m) => m.AgendaPageComponent),
      },
      {
        path: 'parametres',
        title: 'titre.parametres',
        canActivate: [permissionGuard],
        data: { permission: 'CABINET_PARAMETRER' },
        loadComponent: () => import('./features/cabinet/parametres.component').then((m) => m.ParametresComponent),
      },
      {
        path: 'patients',
        title: 'titre.patients',
        canActivate: [permissionGuard],
        data: { permission: 'PATIENT_LIRE' },
        loadComponent: () => import('./features/patients/patients-liste.component').then((m) => m.PatientsListeComponent),
      },
      {
        path: 'patients/nouveau',
        title: 'titre.patientNouveau',
        canActivate: [permissionGuard],
        data: { permission: 'PATIENT_ECRIRE' },
        loadComponent: () => import('./features/patients/patient-formulaire.component').then((m) => m.PatientFormulaireComponent),
      },
      {
        path: 'patients/:id/pec/nouveau',
        title: 'titre.pecNouvelle',
        canActivate: [permissionGuard],
        data: { permission: 'PRISE_EN_CHARGE_ECRIRE' },
        loadComponent: () => import('./features/prise-en-charge/pec-formulaire.component').then((m) => m.PecFormulaireComponent),
      },
      {
        path: 'pec/:id/modifier',
        title: 'titre.pecModifier',
        canActivate: [permissionGuard],
        data: { permission: 'PRISE_EN_CHARGE_ECRIRE', mode: 'modification' },
        loadComponent: () => import('./features/prise-en-charge/pec-formulaire.component').then((m) => m.PecFormulaireComponent),
      },
      {
        path: 'pec/:id/memoire',
        title: 'titre.memoire',
        canActivate: [permissionGuard],
        data: { permission: 'MEMOIRE_SEANCES_LIRE' },
        loadComponent: () => import('./features/memoire/memoire-seances-imprimable.component').then((m) => m.MemoireSeancesImprimableComponent),
      },
      {
        path: 'pec/:id',
        title: 'titre.pec',
        canActivate: [permissionGuard],
        data: { permission: 'PRISE_EN_CHARGE_LIRE' },
        loadComponent: () => import('./features/prise-en-charge/pec-detail.component').then((m) => m.PecDetailComponent),
      },
      {
        path: 'patients/:id/modifier',
        title: 'titre.patientModifier',
        canActivate: [permissionGuard],
        data: { permission: 'PATIENT_ECRIRE' },
        loadComponent: () => import('./features/patients/patient-formulaire.component').then((m) => m.PatientFormulaireComponent),
      },
      {
        path: 'patients/:id',
        title: 'titre.patient',
        canActivate: [permissionGuard],
        data: { permission: 'PATIENT_LIRE' },
        loadComponent: () => import('./features/patients/patient-detail.component').then((m) => m.PatientDetailComponent),
      },
      {
        path: 'factures/:id',
        title: 'titre.facture',
        canActivate: [permissionGuard],
        data: { permission: 'ENCAISSER' },
        loadComponent: () => import('./features/facture/facture-imprimable.component').then((m) => m.FactureImprimableComponent),
      },
      {
        path: 'factures-pec/:id',
        title: 'titre.facturePec',
        canActivate: [permissionGuard],
        data: { permission: 'FACTURE_PEC_GERER' },
        loadComponent: () => import('./features/facture-pec/facture-pec-imprimable.component').then((m) => m.FacturePecImprimableComponent),
      },
      {
        path: 'recus/:id',
        title: 'titre.recu',
        canActivate: [permissionGuard],
        data: { permission: 'ENCAISSER' },
        loadComponent: () => import('./features/encaissement/recu-imprimable.component').then((m) => m.RecuImprimableComponent),
      },
      {
        path: 'encaissements/:id',
        title: 'titre.encaissement',
        canActivate: [permissionGuard],
        data: { permission: 'ENCAISSER' },
        loadComponent: () => import('./features/encaissement/encaissement-detail.component').then((m) => m.EncaissementDetailComponent),
      },
      {
        path: 'caisse',
        title: 'titre.caisse',
        canActivate: [permissionGuard],
        data: { permission: 'ENCAISSER' },
        loadComponent: () => import('./features/encaissement/caisse-jour.component').then((m) => m.CaisseJourComponent),
      },
      {
        path: 'impayes',
        title: 'titre.impayes',
        canActivate: [permissionGuard],
        data: { permission: 'ENCAISSER' },
        loadComponent: () => import('./features/encaissement/impayes-liste.component').then((m) => m.ImpayesListeComponent),
      },
      {
        path: 'utilisateurs',
        title: 'titre.utilisateurs',
        canActivate: [permissionGuard],
        data: { permission: 'UTILISATEUR_GERER' },
        loadComponent: () => import('./features/utilisateurs/utilisateurs-liste.component').then((m) => m.UtilisateursListeComponent),
      },
      {
        path: 'audit',
        title: 'titre.audit',
        canActivate: [permissionGuard],
        data: { permission: 'AUDIT_LIRE' },
        loadComponent: () => import('./features/audit/audit-journal.component').then((m) => m.AuditJournalComponent),
      },
      // S-UI-1b : catalogue des composants communs (routes, garde et composants dans un chunk paresseux). Absent en production, jamais préchargé.
      { path: 'ui', title: 'titre.ui', data: { preload: false }, loadChildren: () => import('./features/ui/ui.routes').then((m) => m.UI_ROUTES) },
    ],
  },
  { path: '**', redirectTo: '' },
];
