import { inject } from '@angular/core';
import { CanActivateFn, Router, Routes } from '@angular/router';
import { AuthService } from './core/auth/auth.service';
import { Dashboard } from './features/dashboard/dashboard';

/** L'accueil montre toute la clinique : un patient ou un prothésiste arrive sur sa première page. */
export const accueilSelonLeRole: CanActivateFn = () => {
  const auth = inject(AuthService);
  if (auth.isEquipe()) return true;
  return inject(Router).parseUrl(auth.isPatient() ? '/services/rendez-vous' : '/services/protheses');
};

/** Pages chargées à la demande (lazy loading). Chaque écran appelle l'API Gateway. */
export const routes: Routes = [
  { path: '', component: Dashboard, canActivate: [accueilSelonLeRole] },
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
