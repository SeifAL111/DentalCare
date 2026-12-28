import { Routes } from '@angular/router';
import { equipeGuard, roleGuard } from './core/guards/role-guard';

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    title: 'Tableau de bord · DentalCare',
    loadComponent: () => import('./features/dashboard/dashboard').then((m) => m.Dashboard),
  },
  {
    path: 'dossiers',
    title: 'Dossiers médicaux · DentalCare',
    canActivate: [roleGuard],
    loadComponent: () => import('./features/patients/patients-page').then((m) => m.PatientsPage),
  },
  {
    path: 'plans',
    title: 'Plans de traitement · DentalCare',
    canActivate: [roleGuard],
    loadComponent: () => import('./features/treatment-plans/plans-page').then((m) => m.PlansPage),
  },
  {
    path: 'plans/:id',
    canActivate: [equipeGuard],
    loadComponent: () => import('./features/treatment-plans/plan-detail').then((m) => m.PlanDetail),
  },
  {
    path: 'catalogue',
    canActivate: [equipeGuard],
    loadComponent: () =>
      import('./features/treatment-plans/acte-catalogue').then((m) => m.ActeCatalogue),
  },
  {
    path: 'services/:key',
    canActivate: [equipeGuard],
    loadComponent: () => import('./shared/components/resource-list').then((m) => m.ResourceList),
  },
  {
    path: 'agenda',
    title: 'Agenda clinique · DentalCare',
    canActivate: [roleGuard],
    loadComponent: () => import('./features/agenda/agenda-page').then((m) => m.AgendaPage),
  },
  {
    path: 'odontogramme',
    title: 'Odontogramme · DentalCare',
    canActivate: [roleGuard],
    loadComponent: () =>
      import('./features/odontogram/odontogram-page').then((m) => m.OdontogramPage),
  },
  {
    path: 'laboratoire',
    title: 'Laboratoire · DentalCare',
    canActivate: [roleGuard],
    loadComponent: () =>
      import('./features/laboratory/laboratory-page').then((m) => m.LaboratoryPage),
  },
  {
    path: 'suivi',
    title: 'Suivi post-opératoire · DentalCare',
    canActivate: [roleGuard],
    loadComponent: () => import('./features/follow-up/follow-up-page').then((m) => m.FollowUpPage),
  },
  {
    path: 'coordination',
    title: 'Coordination · DentalCare',
    canActivate: [roleGuard],
    loadComponent: () =>
      import('./features/coordination/coordination-page').then((m) => m.CoordinationPage),
  },
  {
    path: 'notifications',
    title: 'Notifications · DentalCare',
    loadComponent: () =>
      import('./features/notifications/notifications-page').then((m) => m.NotificationsPage),
  },
  {
    path: 'parametres',
    title: 'Paramètres · DentalCare',
    loadComponent: () => import('./features/settings/settings-page').then((m) => m.SettingsPage),
  },
  { path: '**', redirectTo: '' },
];
