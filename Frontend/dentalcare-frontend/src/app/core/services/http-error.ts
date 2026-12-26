import { HttpErrorResponse } from '@angular/common/http';

/** Message lisible pour une erreur renvoyée par la Gateway ou un microservice. */
export function describeHttpError(err: unknown): string {
  if (!(err instanceof HttpErrorResponse)) {
    return 'Erreur inattendue';
  }
  switch (err.status) {
    case 0:
      return 'API Gateway injoignable (http://localhost:8080)';
    case 401:
      return '401 : session expirée, reconnectez-vous';
    case 403:
      return '403 : action réservée au rôle admin';
    case 404:
      return '404 : ressource introuvable';
    case 503:
      return '503 : microservice indisponible (vérifier Eureka)';
  }
  const body = err.error as { detail?: string; message?: string; title?: string } | null;
  return `${err.status} : ${body?.detail ?? body?.message ?? body?.title ?? err.statusText}`;
}
