import { Component, inject, signal } from '@angular/core';
import { FormBuilder, Validators } from '@angular/forms';
import { MatDialogRef } from '@angular/material/dialog';
import { catchError, of, switchMap } from 'rxjs';
import { ApiClient } from '../../core/services/api-client';
import { describeHttpError } from '../../core/services/http-error';
import { FORM_DIALOG_IMPORTS, FORM_DIALOG_STYLES } from '../../shared/ui/form-dialog';
import { personName } from '../../shared/util/format';
import { EtapeAFaire, etapesAFaire } from '../treatment-plans/etapes-a-faire';
import { PlanService } from '../treatment-plans/plan.service';

interface Laboratoire {
  id: number;
  nom: string;
  statut: string;
}

/** Commande faite à la main. Une date promise passée la rend en retard (événement prothese.en.retard). */
@Component({
  selector: 'app-commande-dialog',
  imports: FORM_DIALOG_IMPORTS,
  template: `
    <form [formGroup]="form" (ngSubmit)="save()">
      <h2 mat-dialog-title>Nouvelle commande</h2>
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
          <mat-label>Étape du plan (facultatif)</mat-label>
          <select matNativeControl formControlName="etapeId">
            <option [ngValue]="null">Aucune (commande hors plan)</option>
            @for (e of etapes(); track e.etape.id) {
              <option [ngValue]="e.etape.id">{{ e.label }}</option>
            }
          </select>
          <mat-hint>Les couronnes à poser des plans acceptés.</mat-hint>
        </mat-form-field>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Prothèse</mat-label>
          <input matInput formControlName="typeProthese" placeholder="Couronne dent 46" maxlength="100" autocomplete="off" />
          <mat-error>Indiquez la prothèse.</mat-error>
        </mat-form-field>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Laboratoire</mat-label>
          <select matNativeControl formControlName="laboratoireId">
            @for (labo of laboratoires(); track labo.id) {
              <option [ngValue]="labo.id">{{ labo.nom }}</option>
            }
          </select>
          <mat-error>Aucun laboratoire en service.</mat-error>
        </mat-form-field>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Promise le</mat-label>
          <input matInput type="date" formControlName="datePromesse" />
          <mat-hint>Une date passée crée une commande en retard, signalée en moins de 30 secondes.</mat-hint>
          <mat-error>Indiquez une date.</mat-error>
        </mat-form-field>
        @if (error()) {
          <p class="notice error" role="alert">{{ error() }}</p>
        }
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" mat-dialog-close>Annuler</button>
        <button mat-flat-button type="submit" [disabled]="busy()">Commander</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: FORM_DIALOG_STYLES,
})
export class CommandeDialog {
  private readonly api = inject(ApiClient);
  private readonly plans = inject(PlanService);
  private readonly ref = inject<MatDialogRef<CommandeDialog, string>>(MatDialogRef);

  protected readonly name = personName;
  protected readonly patients = signal<string[]>([]);
  protected readonly etapes = signal<EtapeAFaire[]>([]);
  protected readonly laboratoires = signal<Laboratoire[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  protected readonly form = inject(FormBuilder).nonNullable.group({
    patientId: ['', Validators.required],
    etapeId: [null as number | null],
    typeProthese: ['', Validators.required],
    laboratoireId: [null as number | null, Validators.required],
    datePromesse: ['', Validators.required],
  });

  constructor() {
    const { patientId, etapeId, laboratoireId, typeProthese } = this.form.controls;
    this.plans.patients().subscribe({ next: (p) => this.patients.set(p), error: (e) => this.error.set(describeHttpError(e)) });
    this.api.get<Laboratoire[]>('/api/laboratoires').subscribe({
      next: (labos) => {
        this.laboratoires.set(labos.filter((l) => l.statut === 'EN_SERVICE'));
        laboratoireId.setValue(this.laboratoires()[0]?.id ?? null);
      },
      error: (e) => this.error.set(describeHttpError(e)),
    });
    patientId.valueChanges
      .pipe(switchMap((id) => {
        etapeId.setValue(null);
        this.etapes.set([]);
        return this.plans.list(id).pipe(catchError(() => of([]))); // sans les plans, la commande hors plan reste possible
      }))
      .subscribe((plans) => this.etapes.set(etapesAFaire(plans).filter((e) => e.etape.acteCode === 'POSE_COURONNE')));
    etapeId.valueChanges.subscribe(() => {
      const etape = this.choix()?.etape;
      if (etape) typeProthese.setValue(etape.dent ? `Couronne dent ${etape.dent}` : 'Couronne');
    });
  }

  private choix(): EtapeAFaire | undefined {
    return this.etapes().find((e) => e.etape.id === this.form.controls.etapeId.value);
  }

  protected save(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    const { patientId, laboratoireId, typeProthese, datePromesse } = this.form.getRawValue();
    const choix = this.choix();
    const commande = {
      patientId, planId: choix?.planId ?? null, etapePlanId: choix?.etape.id ?? null, dent: choix?.etape.dent ?? null, typeProthese, datePromesse,
    };
    this.api.post<{ id: number }>(`/api/protheses?laboratoireId=${laboratoireId}`, commande).subscribe({
      next: (c) => this.ref.close(`Commande n° ${c.id} créée.`),
      error: (err) => {
        this.busy.set(false);
        this.error.set(describeHttpError(err));
      },
    });
  }
}
