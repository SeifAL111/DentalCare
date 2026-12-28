import { Component, inject, signal } from '@angular/core';
import { FormBuilder } from '@angular/forms';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { ApiClient } from '../../core/services/api-client';
import { describeHttpError } from '../../core/services/http-error';
import { FORM_DIALOG_IMPORTS, FORM_DIALOG_STYLES } from '../../shared/ui/form-dialog';
import { codeLabel, personName } from '../../shared/util/format';

/** Vérifie un seul suivi, à une date simulée si besoin (événement suivi.patient.sans.reponse). */
@Component({
  selector: 'app-verification-dialog',
  imports: FORM_DIALOG_IMPORTS,
  template: `
    <form [formGroup]="form" (ngSubmit)="save()">
      <h2 mat-dialog-title>Vérifier les réponses</h2>
      <mat-dialog-content>
        <p><strong>{{ acte }}</strong> · {{ patient }}</p>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Date simulée (facultatif)</mat-label>
          <input matInput type="date" formControlName="date" />
          <mat-hint>Vide = aujourd'hui. Pour la démonstration : trois jours après l'ouverture du suivi, ou plus.</mat-hint>
        </mat-form-field>
        @if (error()) {
          <p class="notice error" role="alert">{{ error() }}</p>
        }
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" mat-dialog-close>Annuler</button>
        <button mat-flat-button type="submit" [disabled]="busy()">Vérifier</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: FORM_DIALOG_STYLES,
})
export class VerificationDialog {
  private readonly api = inject(ApiClient);
  private readonly ref = inject<MatDialogRef<VerificationDialog, string>>(MatDialogRef);
  private readonly suivi = inject<{ id: number; patientId: string; acteCode: string }>(MAT_DIALOG_DATA);

  protected readonly acte = codeLabel(this.suivi.acteCode);
  protected readonly patient = personName(this.suivi.patientId);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly form = inject(FormBuilder).nonNullable.group({ date: '' });

  protected save(): void {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    const { date } = this.form.getRawValue();
    this.api.post<unknown[]>(`/api/suivis/verifier-reponses?suiviId=${this.suivi.id}${date ? `&date=${date}` : ''}`, {}).subscribe({
      next: (signales) =>
        this.ref.close(
          signales.length > 0
            ? 'Patient sans réponse : il est signalé (événement RabbitMQ suivi.patient.sans.reponse).'
            : 'Rien à signaler : aucun contrôle en retard à cette date.',
        ),
      error: (err) => {
        this.busy.set(false);
        this.error.set(describeHttpError(err));
      },
    });
  }
}
