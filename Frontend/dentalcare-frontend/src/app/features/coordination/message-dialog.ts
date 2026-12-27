import { Component, inject, signal } from '@angular/core';
import { FormBuilder, Validators } from '@angular/forms';
import { MatDialogRef } from '@angular/material/dialog';
import { ApiClient } from '../../core/services/api-client';
import { describeHttpError } from '../../core/services/http-error';
import { FORM_DIALOG_IMPORTS, FORM_DIALOG_STYLES } from '../../shared/ui/form-dialog';
import { personName } from '../../shared/util/format';
import { PlanService } from '../treatment-plans/plan.service';

/** Message reçu d'un patient. L'agent Secrétaire le lit et fait une proposition. */
@Component({
  selector: 'app-message-dialog',
  imports: FORM_DIALOG_IMPORTS,
  template: `
    <form [formGroup]="form" (ngSubmit)="save()">
      <h2 mat-dialog-title>Message d'un patient</h2>
      <mat-dialog-content>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Patient</mat-label>
          <select matNativeControl formControlName="patientId">
            @for (id of patients(); track id) {
              <option [ngValue]="id">{{ name(id) }}</option>
            }
          </select>
          <mat-error>Choisissez un patient.</mat-error>
        </mat-form-field>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Son message</mat-label>
          <textarea matInput rows="4" maxlength="500" formControlName="contenu"
                    placeholder="Je ne suis pas libre ce jour-là, plutôt un matin ?"></textarea>
          <mat-hint>Aucun rendez-vous ne change avant votre accord.</mat-hint>
          <mat-error>Écrivez le message.</mat-error>
        </mat-form-field>
        @if (error()) {
          <p class="notice error" role="alert">{{ error() }}</p>
        }
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" mat-dialog-close>Annuler</button>
        <button mat-flat-button type="submit" [disabled]="busy()">Enregistrer</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: FORM_DIALOG_STYLES,
})
export class MessageDialog {
  private readonly api = inject(ApiClient);
  private readonly ref = inject<MatDialogRef<MessageDialog, string>>(MatDialogRef);

  protected readonly name = personName;
  protected readonly patients = signal<string[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  protected readonly form = inject(FormBuilder).nonNullable.group({
    patientId: ['', Validators.required],
    contenu: ['', [Validators.required, Validators.pattern(/\S/)]],
  });

  constructor() {
    inject(PlanService).patients().subscribe({ next: (p) => this.patients.set(p), error: (e) => this.error.set(describeHttpError(e)) });
  }

  protected save(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    this.api.post('/api/assistant/messages', this.form.getRawValue()).subscribe({
      next: () => this.ref.close('Message enregistré. La proposition arrive dans quelques secondes : cliquez sur « Actualiser ».'),
      error: (err) => {
        this.busy.set(false);
        this.error.set(describeHttpError(err));
      },
    });
  }
}
