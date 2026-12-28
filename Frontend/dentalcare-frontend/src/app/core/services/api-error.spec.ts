import { HttpErrorResponse } from '@angular/common/http';
import { messageErreur } from './api-error';

const reponse = (status: number, error: unknown) => new HttpErrorResponse({ status, error });

describe('messageErreur', () => {
  it('reads the message whatever the service calls it', () => {
    expect(messageErreur(reponse(409, { message: 'Créneau pris' }))).toBe('Créneau pris');
    expect(messageErreur(reponse(409, { erreur: 'Transition interdite' }))).toBe(
      'Transition interdite',
    );
    expect(messageErreur(reponse(404, { detail: 'Dossier introuvable' }))).toBe(
      'Dossier introuvable',
    );
  });

  it('says so when the service or the gateway is down', () => {
    expect(messageErreur(reponse(0, null))).toContain('ne répond pas');
    expect(messageErreur(reponse(503, { message: 'Unable to find instance' }))).toContain(
      'ne répond pas',
    );
  });

  it('keeps the explanation of a service that waits for another one', () => {
    expect(messageErreur(reponse(503, { erreur: 'Agenda indisponible' }))).toBe(
      'Agenda indisponible',
    );
  });

  it('explains a refusal by the role, whatever the body says', () => {
    expect(messageErreur(reponse(403, { message: 'Forbidden' }))).toContain('Votre rôle');
    expect(messageErreur(reponse(401, null))).toContain('reconnectez-vous');
  });

  it('falls back to the status when the body has no message', () => {
    expect(messageErreur(reponse(500, 'oops'))).toContain('500');
    expect(messageErreur(reponse(418, null))).toContain('418');
  });
});
