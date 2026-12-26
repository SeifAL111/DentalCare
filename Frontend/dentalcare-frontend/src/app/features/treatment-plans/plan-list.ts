import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormArray, FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { describeHttpError } from '../../core/services/http-error';
import { Acte, Plan } from './plan.models';
import { PlanService } from './plan.service';

@Component({
  selector: 'app-plan-list',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    DatePipe,
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
  ],
  template: `
    <h1 class="page-title">Plans de traitement</h1>

    <mat-card appearance="outlined" class="block">
      <mat-card-header><mat-card-title>Nouveau plan (brouillon)</mat-card-title></mat-card-header>
      <mat-card-content>
        <form [formGroup]="form" (ngSubmit)="create()">
          <mat-form-field appearance="outline" class="wide">
            <mat-label>Identifiant du patient</mat-label>
            <input matInput formControlName="patientId" placeholder="patient-ahmed" />
            @if (form.controls.patientId.hasError('required') && form.controls.patientId.touched) {
              <mat-error>Le patient est obligatoire</mat-error>
            }
          </mat-form-field>

          <div formArrayName="etapes">
            @for (etape of etapes.controls; track $index; let i = $index) {
              <div class="row" [formGroupName]="i">
                <span class="ordre">{{ i + 1 }}.</span>
                <mat-form-field appearance="outline">
                  <mat-label>Acte</mat-label>
                  <mat-select formControlName="acteCode">
                    @for (acte of actes(); track acte.code) {
                      <mat-option [value]="acte.code">{{ acte.libelle }} ({{ acte.code }})</mat-option>
                    }
                  </mat-select>
                </mat-form-field>
                <mat-form-field appearance="outline" class="dent">
                  <mat-label>Dent (FDI)</mat-label>
                  <input matInput type="number" formControlName="dent" />
                </mat-form-field>
                <button mat-button type="button" (click)="removeEtape(i)" [disabled]="etapes.length === 1">
                  Retirer
                </button>
              </div>
            }
          </div>

          <div class="actions">
            <button mat-stroked-button type="button" (click)="addEtape()">Ajouter une étape</button>
            <button mat-flat-button type="submit" [disabled]="form.invalid || saving()">Créer le plan</button>
          </div>
          @if (formError()) {
            <p class="error">{{ formError() }}</p>
          }
        </form>
      </mat-card-content>
    </mat-card>

    <div class="filter">
      <mat-form-field appearance="outline">
        <mat-label>Filtrer par patient</mat-label>
        <input matInput #filter (keyup.enter)="load(filter.value)" />
      </mat-form-field>
      <button mat-button type="button" (click)="load(filter.value)">Rechercher</button>
    </div>

    @if (error()) {
      <p class="error">{{ error() }}</p>
    }
    <table class="data">
      <thead>
        <tr><th>#</th><th>Patient</th><th>Statut</th><th>Étapes</th><th>Devis</th><th>Créé le</th><th></th></tr>
      </thead>
      <tbody>
        @for (plan of plans(); track plan.id) {
          <tr>
            <td>{{ plan.id }}</td>
            <td>{{ plan.patientId }}</td>
            <td>{{ plan.statut }}</td>
            <td>{{ plan.etapes.length }}</td>
            <td>{{ plan.devis?.montantTotal ?? '-' }}</td>
            <td>{{ plan.creeLe | date: 'short' }}</td>
            <td><a mat-button [routerLink]="['/plans', plan.id]">Détail</a></td>
          </tr>
        } @empty {
          <tr><td colspan="7" class="muted">Aucun plan.</td></tr>
        }
      </tbody>
    </table>
  `,
  styles: `
    .block { margin-bottom: 1.5rem; }
    .wide { width: 320px; }
    .row { display: flex; gap: 0.75rem; align-items: baseline; }
    .ordre { width: 1.5rem; }
    .dent { width: 120px; }
    .actions { display: flex; gap: 0.75rem; }
    .filter { display: flex; gap: 0.5rem; align-items: baseline; }
  `,
})
export class PlanList implements OnInit {
  private readonly service = inject(PlanService);
  private readonly router = inject(Router);
  private readonly fb = inject(FormBuilder);

  protected readonly plans = signal<Plan[]>([]);
  protected readonly actes = signal<Acte[]>([]);
  protected readonly error = signal('');
  protected readonly formError = signal('');
  protected readonly saving = signal(false);

  protected readonly form = this.fb.nonNullable.group({
    patientId: ['', Validators.required],
    etapes: this.fb.array([this.newEtape()]),
  });

  get etapes(): FormArray {
    return this.form.controls.etapes;
  }

  ngOnInit(): void {
    this.load();
    this.service.catalogue().subscribe({
      next: (actes) => this.actes.set(actes),
      error: (err) => this.formError.set(describeHttpError(err)),
    });
  }

  load(patientId?: string): void {
    this.error.set('');
    this.service.list(patientId?.trim() || undefined).subscribe({
      next: (plans) => this.plans.set(plans),
      error: (err) => this.error.set(describeHttpError(err)),
    });
  }

  addEtape(): void {
    this.etapes.push(this.newEtape());
  }

  removeEtape(index: number): void {
    this.etapes.removeAt(index);
  }

  create(): void {
    const value = this.form.getRawValue();
    this.saving.set(true);
    this.formError.set('');
    this.service
      .create({
        patientId: value.patientId.trim(),
        etapes: value.etapes.map((e, i) => ({
          ordre: i + 1,
          acteCode: e.acteCode,
          dent: e.dent === null || e.dent === '' ? null : Number(e.dent),
        })),
      })
      .subscribe({
        next: (plan) => this.router.navigate(['/plans', plan.id]),
        error: (err) => {
          this.formError.set(describeHttpError(err));
          this.saving.set(false);
        },
      });
  }

  private newEtape() {
    return this.fb.nonNullable.group({
      acteCode: ['', Validators.required],
      dent: [null as number | string | null],
    });
  }
}
