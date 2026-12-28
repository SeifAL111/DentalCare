import { Component, inject, signal } from '@angular/core';
import { FormBuilder, Validators } from '@angular/forms';
import { MatDialogRef } from '@angular/material/dialog';
import { ApiClient } from '../../core/services/api-client';
import { describeHttpError } from '../../core/services/http-error';
import { FORM_DIALOG_IMPORTS, FORM_DIALOG_STYLES } from '../../shared/ui/form-dialog';
import { personName } from '../../shared/util/format';
import { PlanService } from '../treatment-plans/plan.service';

/** Note du dentiste. L'agent Clinique la lit et propose un plan ; rien n'est créé avant l'approbation. */
@Component({
  selector: 'app-note-dialog',
  imports: FORM_DIALOG_IMPORTS,
  template: `
    <form [formGroup]="form" (ngSubmit)="save()">
      <h2 mat-dialog-title>Plan à partir d'une note</h2>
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
          <mat-label>Votre note</mat-label>
          <textarea matInput rows="4" maxlength="500" formControlName="note"
                    placeholder="Détartrage, puis dévitalisation, empreinte et couronne sur la 46."></textarea>
          <mat-hint>Écrivez seulement les actes à faire, avec le numéro de chaque dent.</mat-hint>
          <mat-error>Écrivez la note.</mat-error>
        </mat-form-field>
        @if (error()) {
          <p class="notice error" role="alert">{{ error() }}</p>
        }
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" mat-dialog-close>Annuler</button>
        <button mat-flat-button type="submit" [disabled]="busy()">{{ busy() ? 'Lecture de la note…' : 'Proposer un plan' }}</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: FORM_DIALOG_STYLES,
})
export class NoteDialog {
  private readonly api = inject(ApiClient);
  private readonly ref = inject<MatDialogRef<NoteDialog, boolean>>(MatDialogRef);

  protected readonly name = personName;
  protected readonly patients = signal<string[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  protected readonly form = inject(FormBuilder).nonNullable.group({
    patientId: ['', Validators.required],
    note: ['', [Validators.required, Validators.pattern(/\S/)]],
  });

  constructor() {
    inject(PlanService).patients().subscribe({ next: (p) => this.patients.set(p), error: (e) => this.error.set(describeHttpError(e)) });
  }

  protected save(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    this.api.post('/api/assistant/plans', this.form.getRawValue()).subscribe({
      next: () => this.ref.close(true),
      error: (err) => {
        this.busy.set(false);
        this.error.set(describeHttpError(err));
      },
    });
  }
}
