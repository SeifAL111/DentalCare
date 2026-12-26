import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { from, switchMap } from 'rxjs';
import { API_GATEWAY_URL } from '../services/api-config';
import { AuthService } from './auth.service';

/** Ajoute « Authorization: Bearer <token> » aux requêtes envoyées à l'API Gateway. */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const gatewayUrl = inject(API_GATEWAY_URL);
  if (!req.url.startsWith(gatewayUrl)) {
    return next(req);
  }
  const auth = inject(AuthService);
  return from(auth.token()).pipe(
    switchMap((token) =>
      next(token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req),
    ),
  );
};
