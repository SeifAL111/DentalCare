import { Routes } from '@angular/router';
import { Dashboard } from './features/dashboard/dashboard';

/** Pages chargées à la demande (lazy loading). Chaque écran appelle l'API Gateway. */
export const routes: Routes = [
  { path: '', component: Dashboard },
  {
    path: 'plans',
    loadComponent: () => import('./features/treatment-plans/plan-list').then((m) => m.PlanList),
  },
  {
    path: 'plans/:id',
    loadComponent: () => import('./features/treatment-plans/plan-detail').then((m) => m.PlanDetail),
  },
  {
    path: 'catalogue',
    loadComponent: () =>
      import('./features/treatment-plans/acte-catalogue').then((m) => m.ActeCatalogue),
  },
  {
    path: 'services/:key',
    loadComponent: () =>
      import('./shared/components/resource-list').then((m) => m.ResourceList),
  },
  { path: '**', redirectTo: '' },
];
