import { Component, inject, signal } from '@angular/core';
import { FormBuilder, Validators } from '@angular/forms';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { ApiClient } from '../../core/services/api-client';
import { describeHttpError } from '../../core/services/http-error';
import { FORM_DIALOG_IMPORTS, FORM_DIALOG_STYLES } from '../../shared/ui/form-dialog';
import { codeLabel, personName } from '../../shared/util/format';

interface Protocole {
  jours: number[];
  questions: { id: number; libelle: string; seuilAlerte: number }[];
}

/** Réponse du patient à une question de son suivi. Au-dessus du seuil : événement suivi.complication.suspectee. */
@Component({
  selector: 'app-reponse-dialog',
  imports: FORM_DIALOG_IMPORTS,
  template: `
    <form [formGroup]="form" (ngSubmit)="save()">
      <h2 mat-dialog-title>Enregistrer une réponse</h2>
      <mat-dialog-content>
        <p><strong>{{ acte }}</strong> · {{ patient }}</p>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Jour de contrôle</mat-label>
          <select matNativeControl formControlName="jour">
            @for (jour of protocole()?.jours; track jour) {
              <option [ngValue]="jour">J+{{ jour }}</option>
            }
          </select>
          <mat-error>Choisissez le jour.</mat-error>
        </mat-form-field>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Question</mat-label>
          <select matNativeControl formControlName="questionId">
            @for (q of protocole()?.questions; track q.id) {
              <option [ngValue]="q.id">{{ q.libelle }}</option>
            }
          </select>
          <mat-hint>Alerte à partir de {{ seuil() }}</mat-hint>
          <mat-error>Choisissez une question.</mat-error>
        </mat-form-field>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Valeur (0 à 10)</mat-label>
          <input matInput type="number" min="0" max="10" step="1" formControlName="valeur" />
          <mat-error>Un nombre entier de 0 à 10</mat-error>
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
export class ReponseDialog {
  private readonly api = inject(ApiClient);
  private readonly ref = inject<MatDialogRef<ReponseDialog, string>>(MatDialogRef);
  private readonly suivi = inject<{ id: number; protocoleId: number; patientId: string; acteCode: string }>(MAT_DIALOG_DATA);

  protected readonly acte = codeLabel(this.suivi.acteCode);
  protected readonly patient = personName(this.suivi.patientId);
  protected readonly protocole = signal<Protocole | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  protected readonly form = inject(FormBuilder).group({
    jour: [null as number | null, Validators.required],
    questionId: [null as number | null, Validators.required],
    valeur: [null as number | null, [Validators.required, Validators.pattern(/^([0-9]|10)$/)]],
  });

  constructor() {
    this.api.get<Protocole>(`/api/protocoles/${this.suivi.protocoleId}`).subscribe({
      next: (protocole) => {
        this.protocole.set(protocole);
        this.form.patchValue({ questionId: protocole.questions[0]?.id });
      },
      error: (err) => this.error.set(describeHttpError(err)),
    });
  }

  protected seuil(): number | string {
    const id = this.form.controls.questionId.value;
    return this.protocole()?.questions.find((q) => q.id === id)?.seuilAlerte ?? '–';
  }

  protected save(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    this.api
      .post<{ alerteCreee: boolean; motifAlerte: string }>(`/api/suivis/${this.suivi.id}/reponses`, this.form.value)
      .subscribe({
        next: (r) =>
          this.ref.close(
            r.alerteCreee
              ? `Alerte levée : ${r.motifAlerte} (événement RabbitMQ suivi.complication.suspectee).`
              : 'Réponse enregistrée, aucune alerte.',
          ),
        error: (err) => {
          this.busy.set(false);
          this.error.set(describeHttpError(err));
        },
      });
  }
}
