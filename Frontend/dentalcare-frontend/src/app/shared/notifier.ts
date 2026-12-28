import { Injectable, inject } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Observable } from 'rxjs';
import { messageErreur } from '../core/services/api-error';

/** Runs a user action and reports its outcome in a snack bar. */
@Injectable({ providedIn: 'root' })
export class Notifier {
  private readonly snackBar = inject(MatSnackBar);

  informer(texte: string) {
    this.snackBar.open(texte, 'OK', { duration: 6000 });
  }

  executer<T>(
    action: Observable<T>,
    succes: string | ((resultat: T) => string),
    ensuite?: (resultat: T) => void,
  ) {
    action.subscribe({
      next: (resultat) => {
        const texte = typeof succes === 'string' ? succes : succes(resultat);
        this.snackBar.open(texte, 'OK', { duration: 4000 });
        ensuite?.(resultat);
      },
      error: (error: unknown) => {
        this.snackBar.open(messageErreur(error), 'Fermer', {
          duration: 9000,
          politeness: 'assertive',
          panelClass: 'snack-erreur',
        });
      },
    });
  }
}
