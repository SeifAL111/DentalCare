import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, Validators } from '@angular/forms';
import { MatDialogRef } from '@angular/material/dialog';
import { catchError, of, switchMap } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { ApiClient } from '../../core/services/api-client';
import { describeHttpError } from '../../core/services/http-error';
import { FORM_DIALOG_IMPORTS, FORM_DIALOG_STYLES } from '../../shared/ui/form-dialog';
import { codeLabel, personName } from '../../shared/util/format';
import { EtapeAFaire, prochainesEtapes } from '../treatment-plans/etapes-a-faire';
import { PlanService } from '../treatment-plans/plan.service';
import { BouchePatient } from './bouche-patient';

/** Codes d'acte de odontogramme-actes (enum TypeActe). */
const ACTES = ['DIAGNOSTIC_CARIE', 'DETARTRAGE', 'SOIN_CARIE', 'DEVITALISATION', 'EXTRACTION', 'EMPREINTE', 'IMPLANT', 'POSE_COURONNE'];

/** Enregistre un acte (événement acte.realise). Se ferme avec le message de confirmation. */
@Component({
  selector: 'app-acte-dialog',
  imports: [FORM_DIALOG_IMPORTS, BouchePatient],
  template: `
    <form [formGroup]="form" (ngSubmit)="save()">
      <h2 mat-dialog-title>Enregistrer un acte</h2>
      <mat-dialog-content class="champs">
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
          <mat-label>Étape du plan (facultatif)</mat-label>
          <select matNativeControl formControlName="etapeId">
            <option [ngValue]="null">Aucune (acte hors plan)</option>
            @for (e of etapes(); track e.etape.id) {
              <option [ngValue]="e.etape.id">{{ e.label }}</option>
            }
          </select>
          <mat-hint>La prochaine étape possible de chaque plan accepté.</mat-hint>
        </mat-form-field>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Acte</mat-label>
          <select matNativeControl formControlName="typeActe">
            @for (code of actes; track code) {
              <option [ngValue]="code">{{ label(code) }}</option>
            }
          </select>
          <mat-error>Choisissez un acte.</mat-error>
        </mat-form-field>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Dent</mat-label>
          <input matInput inputmode="numeric" formControlName="dent" placeholder="46" autocomplete="off" />
          <mat-error>De 11 à 48 (FDI)</mat-error>
        </mat-form-field>
        <app-bouche-patient [patientId]="valeurs().patientId || null" [etapes]="etapesDuFilm()" aide="Choisissez la dent soignée."
                            [choisie]="dentChoisie()" (choisieChange)="form.patchValue({ dent: '' + $event })" />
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
  styles: [
    FORM_DIALOG_STYLES,
    `
      /* Deux champs par ligne, puis l'arcade sur toute la largeur */
      @media (min-width: 701px) {
        .champs { display: grid; grid-template-columns: 1fr 1fr; align-items: start; }
        .champs > :nth-child(-n + 2) { margin-top: 0.5rem; }
        app-bouche-patient, .champs > p { grid-column: 1 / -1; }
      }
    `,
  ],
})
export class ActeDialog {
  private readonly api = inject(ApiClient);
  private readonly plans = inject(PlanService);
  private readonly user = inject(AuthService).username;
  private readonly ref = inject<MatDialogRef<ActeDialog, string>>(MatDialogRef);

  protected readonly actes = ACTES;
  protected readonly label = codeLabel;
  protected readonly name = personName;
  protected readonly patients = signal<string[]>([]);
  protected readonly etapes = signal<EtapeAFaire[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  protected readonly form = inject(FormBuilder).nonNullable.group({
    patientId: ['', Validators.required],
    etapeId: [null as number | null],
    typeActe: ['', Validators.required],
    dent: ['', [Validators.required, Validators.pattern(/^[1-4][1-8]$/)]],
  });

  protected readonly valeurs = toSignal(this.form.valueChanges, { initialValue: this.form.value });
  protected readonly dentChoisie = computed(() => Number(this.valeurs().dent) || null);
  protected readonly etapesDuFilm = computed(() => this.etapes().map((e) => e.etape));

  constructor() {
    const { patientId, etapeId } = this.form.controls;
    this.plans.patients().subscribe({ next: (p) => this.patients.set(p), error: (e) => this.error.set(describeHttpError(e)) });
    patientId.valueChanges
      .pipe(switchMap((id) => {
        etapeId.setValue(null);
        this.etapes.set([]);
        return this.plans.list(id).pipe(catchError(() => of([]))); // sans les plans, l'acte hors plan reste possible
      }))
      .subscribe((plans) => this.etapes.set(prochainesEtapes(plans)));
    // L'étape choisie donne l'acte et la dent
    etapeId.valueChanges.subscribe((id) => {
      const etape = this.etapes().find((e) => e.etape.id === id)?.etape;
      if (etape) {
        const typeActe = etape.acteCode === 'DEVIT' ? 'DEVITALISATION' : etape.acteCode;
        this.form.patchValue({ typeActe, dent: etape.dent ? String(etape.dent) : '' });
      }
    });
  }

  protected save(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    const { patientId, etapeId, typeActe, dent } = this.form.getRawValue();
    this.api
      .post<{ id: number }>('/api/actes', { patientId, dentisteId: this.user(), dent: Number(dent), typeActe, etapePlanId: etapeId })
      .subscribe({
        next: (acte) => this.ref.close(`Acte n° ${acte.id} enregistré (événement RabbitMQ acte.realise).`),
        error: (err) => {
          this.busy.set(false);
          this.error.set(describeHttpError(err));
        },
      });
  }
}
