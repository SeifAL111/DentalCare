import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { peutAcceder } from '../navigation';
import { Session } from '../services/session';

/** Sends the user back to the dashboard when the page is not meant for their role. */
export const roleGuard: CanActivateFn = (route) =>
  peutAcceder(inject(Session).role(), `/${route.routeConfig?.path ?? ''}`) ||
  inject(Router).createUrlTree(['/']);

/** Detail pages that have no menu entry of their own and read data reserved to the clinic team. */
export const equipeGuard: CanActivateFn = () =>
  inject(Session).estEquipe() || inject(Router).createUrlTree(['/']);
