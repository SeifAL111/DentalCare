import { HttpErrorResponse } from '@angular/common/http';

/** Message lisible pour une erreur renvoyée par la Gateway ou un microservice. */
export function describeHttpError(err: unknown): string {
  if (!(err instanceof HttpErrorResponse)) {
    return 'Erreur inattendue';
  }
  const body = err.error as { detail?: string; message?: string; erreur?: string; title?: string } | null;
  switch (err.status) {
    case 0:
      return 'L’API Gateway ne répond pas. Vérifiez que les conteneurs Docker sont démarrés.';
    case 401:
      return 'Session expirée, reconnectez-vous (401).';
    case 403:
      return 'Votre rôle ne permet pas cette action (403).';
    case 404:
      return 'Élément introuvable (404).';
    case 500: // la Gateway répond 500 tant qu'elle ne sait pas que le service est arrêté
    case 502:
    case 503:
    case 504:
      // « erreur » : le microservice répond et explique lui-même quel autre service est arrêté
      return body?.erreur ? `${err.status} : ${body.erreur}` : `Ce service est indisponible pour le moment (${err.status}). Réessayez dans quelques secondes.`;
  }
  return `${err.status} : ${body?.detail ?? body?.message ?? body?.erreur ?? body?.title ?? err.statusText}`;
}
