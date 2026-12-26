import { HttpErrorResponse } from '@angular/common/http';

/** Message lisible pour une erreur renvoyée par la Gateway ou un microservice. */
export function describeHttpError(err: unknown): string {
  if (!(err instanceof HttpErrorResponse)) {
    return 'Erreur inattendue';
  }
  switch (err.status) {
    case 0:
      return 'L’API Gateway ne répond pas. Vérifiez que les conteneurs Docker sont démarrés.';
    case 401:
      return 'Session expirée, reconnectez-vous (401).';
    case 403:
      return 'Action réservée au rôle admin (403).';
    case 404:
      return 'Élément introuvable (404).';
    case 500: // la Gateway répond 500 tant qu'elle ne sait pas que le service est arrêté
    case 502:
    case 503:
    case 504:
      return `Ce service est indisponible pour le moment (${err.status}). Réessayez dans quelques secondes.`;
  }
  const body = err.error as { detail?: string; message?: string; erreur?: string; title?: string } | null;
  return `${err.status} : ${body?.detail ?? body?.message ?? body?.erreur ?? body?.title ?? err.statusText}`;
}
