import { HttpErrorResponse } from '@angular/common/http';

/** The gateway answers 500 until it knows that the service behind it is stopped. */
const SERVICE_DOWN = [0, 500, 502, 503, 504];

/**
 * Turns any HTTP failure into a sentence for the user.
 * The services do not share one error format: `message` (plan, agenda, odontogramme, suivi),
 * `erreur` (laboratoire, coordination) or `detail` (dossier médical).
 */
export function messageErreur(error: unknown): string {
  // rxResource wraps what is not an Error instance and keeps the original one as its cause.
  const source = error instanceof Error && error.cause ? error.cause : error;
  if (!(source instanceof HttpErrorResponse)) {
    return 'Une erreur inattendue est survenue.';
  }
  if (source.status === 401) {
    return 'Session expirée, reconnectez-vous (401).';
  }
  if (source.status === 403) {
    return 'Votre rôle ne permet pas cette action (403).';
  }
  const body: unknown = source.error;
  if (SERVICE_DOWN.includes(source.status)) {
    // `erreur`: the service answers and explains which other service is stopped.
    const erreur = body && typeof body === 'object' && 'erreur' in body ? body.erreur : null;
    return typeof erreur === 'string'
      ? erreur
      : `Le service ne répond pas pour le moment (${source.status}). Réessayez dans quelques secondes.`;
  }
  if (body && typeof body === 'object') {
    const { message, erreur, detail } = body as Record<string, unknown>;
    const text = message ?? erreur ?? detail;
    if (typeof text === 'string' && text) {
      return text;
    }
  }
  return `Le service a répondu avec une erreur ${source.status}.`;
}
