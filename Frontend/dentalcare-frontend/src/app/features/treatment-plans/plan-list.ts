import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormArray, FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Title } from '@angular/platform-browser';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { describeHttpError } from '../../core/services/http-error';
import { StatusBadge } from '../../shared/ui/status-badge';
import { personName } from '../../shared/util/format';
import { Acte, Plan } from './plan.models';
import { PlanService } from './plan.service';

/** Numérotation FDI des dents adultes : quadrant 1 à 4, dent 1 à 8. */
const DENT_FDI = /^[1-4][1-8]$/;

@Component({
  selector: 'app-plan-list',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    DatePipe,
    DecimalPipe,
    MatButtonModule,
    MatProgressBarModule,
    StatusBadge,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
  ],
  template: `
    <header class="page-header">
      <div>
        <h1 class="page-title">Plans de traitement</h1>
        <p class="muted">Un plan commence en brouillon, puis il est proposé au patient et accepté.</p>
      </div>
      <button mat-flat-button type="button" (click)="formOpen.set(!formOpen())" [attr.aria-expanded]="formOpen()">
        {{ formOpen() ? 'Fermer le formulaire' : 'Nouveau plan' }}
      </button>
    </header>

    @if (formOpen()) {
      <section class="panel" aria-label="Nouveau plan">
        <form [formGroup]="form" (ngSubmit)="create()">
          <mat-form-field appearance="outline" class="patient">
            <mat-label>Patient</mat-label>
            <input matInput formControlName="patientId" placeholder="patient-ahmed" list="patients" autocomplete="off" />
            <mat-hint>Identifiant du dossier médical</mat-hint>
            <mat-error>Indiquez le patient.</mat-error>
          </mat-form-field>
          <datalist id="patients">
            @for (id of patients(); track id) {
              <option [value]="id">{{ name(id) }}</option>
            }
          </datalist>

          <div formArrayName="etapes">
            @for (etape of etapes.controls; track etape; let i = $index) {
              <div class="row" [formGroupName]="i">
                <span class="ordre" aria-hidden="true">{{ i + 1 }}</span>
                <mat-form-field appearance="outline" class="acte">
                  <mat-label>Acte de l'étape {{ i + 1 }}</mat-label>
                  <mat-select formControlName="acteCode">
                    @for (acte of actes(); track acte.code) {
                      <mat-option [value]="acte.code">{{ acte.libelle }} · {{ acte.tarif | number: '1.2-2' }} TND</mat-option>
                    }
                  </mat-select>
                  <mat-error>Choisissez un acte.</mat-error>
                </mat-form-field>
                <mat-form-field appearance="outline" class="dent">
                  <mat-label>Dent</mat-label>
                  <input matInput inputmode="numeric" formControlName="dent" placeholder="36" />
                  <mat-error>De 11 à 48 (FDI)</mat-error>
                </mat-form-field>
                @if (etapes.length > 1) {
                  <button mat-button type="button" (click)="removeEtape(i)">Retirer</button>
                }
              </div>
            }
          </div>
          <button mat-button type="button" (click)="addEtape()">+ Ajouter une étape</button>

          @if (formError()) {
            <p class="error" role="alert">{{ formError() }}</p>
          }
          <div class="submit">
            <span>Devis estimé : <strong>{{ total() | number: '1.2-2' }} TND</strong></span>
            <button mat-flat-button type="submit" [disabled]="saving()">Créer le plan</button>
          </div>
        </form>
      </section>
    }

    <form class="filter" (submit)="$event.preventDefault(); load(filter.value)">
      <mat-form-field appearance="outline" subscriptSizing="dynamic">
        <mat-label>Identifiant du patient</mat-label>
        <input matInput type="search" #filter placeholder="patient-ahmed" />
      </mat-form-field>
      <button mat-stroked-button type="submit">Filtrer</button>
    </form>

    @if (loading()) {
      <mat-progress-bar mode="indeterminate" aria-label="Chargement" />
    }
    @if (error()) {
      <p class="notice error" role="alert">{{ error() }}</p>
    } @else if (plans().length > 0) {
      <div class="table-wrap">
        <table class="data">
          <thead>
            <tr>
              <th scope="col">Plan</th><th scope="col">Patient</th><th scope="col">Statut</th><th scope="col">Avancement</th>
              <th scope="col" class="num">Devis</th><th scope="col">Créé le</th>
            </tr>
          </thead>
          <tbody>
            @for (plan of plans(); track plan.id) {
              <tr>
                <td data-label="Plan"><a [routerLink]="['/plans', plan.id]">Plan n° {{ plan.id }}</a></td>
                <td data-label="Patient">{{ name(plan.patientId) }}</td>
                <td data-label="Statut"><app-status [value]="plan.statut" /></td>
                <td data-label="Avancement">{{ done(plan) }} / {{ plan.etapes.length }} étape{{ plan.etapes.length > 1 ? 's' : '' }}</td>
                <td class="num" data-label="Devis">{{ plan.devis ? (plan.devis.montantTotal | number: '1.2-2') + ' TND' : '–' }}</td>
                <td data-label="Créé le">{{ plan.creeLe | date: 'd MMM yyyy, HH:mm' }}</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    } @else if (!loading()) {
      <p class="notice muted">
        {{ filtered() ? 'Aucun plan pour ce patient. Videz le champ puis cliquez sur « Filtrer » pour tout revoir.'
                      : "Aucun plan pour l'instant. Utilisez « Nouveau plan » pour en créer un." }}
      </p>
    }
    <p class="source">plan-traitement · <code>GET /api/plans</code> via l'API Gateway</p>
  `,
  styles: `
    .panel { margin-bottom: 1.5rem; }
    .patient { width: min(100%, 340px); margin-bottom: 1rem; }
    .row { display: flex; flex-wrap: wrap; gap: 0.75rem; align-items: baseline; }
    .ordre { width: 1.25rem; font: var(--mat-sys-title-medium); color: var(--mat-sys-primary); }
    .acte { flex: 1 1 220px; max-width: 420px; }
    .dent { width: 160px; }
    .submit {
      display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 1rem;
      margin-top: 1rem; padding-top: 1rem; border-top: 1px solid var(--mat-sys-outline-variant);
    }
    .filter { display: flex; flex-wrap: wrap; gap: 0.75rem; align-items: center; margin-bottom: 1rem; }
    td a { color: var(--mat-sys-primary); font-weight: 500; }
  `,
})
export class PlanList implements OnInit {
  private readonly service = inject(PlanService);
  private readonly router = inject(Router);
  private readonly fb = inject(FormBuilder);

  /** /plans?nouveau=1 ouvre directement le formulaire. */
  readonly nouveau = input<string>();

  protected readonly plans = signal<Plan[]>([]);
  protected readonly actes = signal<Acte[]>([]);
  protected readonly error = signal('');
  protected readonly formError = signal('');
  protected readonly saving = signal(false);
  protected readonly loading = signal(false);
  protected readonly filtered = signal(false);
  protected readonly formOpen = signal(false);
  protected readonly patients = signal<string[]>([]);
  protected readonly name = personName;

  protected readonly form = this.fb.nonNullable.group({
    patientId: ['', Validators.required],
    etapes: this.fb.array([this.newEtape()]),
  });

  private readonly formValue = toSignal(this.form.valueChanges, { initialValue: this.form.value });
  /** Somme des tarifs des actes choisis (le devis définitif est calculé par plan-traitement). */
  protected readonly total = computed(() =>
    (this.formValue().etapes ?? []).reduce(
      (sum, etape) => sum + (this.actes().find((acte) => acte.code === etape.acteCode)?.tarif ?? 0),
      0,
    ),
  );

  constructor() {
    inject(Title).setTitle('Plans de traitement · DentalCare');
  }

  get etapes(): FormArray {
    return this.form.controls.etapes;
  }

  ngOnInit(): void {
    this.formOpen.set(!!this.nouveau());
    this.load();
    this.service.catalogue().subscribe({
      next: (actes) => this.actes.set(actes),
      error: (err) => this.formError.set(describeHttpError(err)),
    });
    // Suggestions seulement : sans dossier-medical, on peut toujours saisir l'identifiant
    this.service.patients().subscribe({ next: (ids) => this.patients.set(ids), error: () => this.patients.set([]) });
  }

  protected done(plan: Plan): number {
    return plan.etapes.filter((etape) => etape.statut === 'REALISEE').length;
  }

  load(patientId?: string): void {
    this.error.set('');
    this.loading.set(true);
    this.filtered.set(!!patientId?.trim());
    this.service.list(patientId?.trim() || undefined).subscribe({
      next: (plans) => {
        this.plans.set(plans);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(describeHttpError(err));
        this.loading.set(false);
      },
    });
  }

  addEtape(): void {
    this.etapes.push(this.newEtape());
  }

  removeEtape(index: number): void {
    this.etapes.removeAt(index);
  }

  create(): void {
    // Double-clic : le bouton n'est grisé qu'au prochain affichage
    if (this.saving()) return;
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    this.saving.set(true);
    this.formError.set('');
    this.service
      .create({
        patientId: value.patientId.trim(),
        etapes: value.etapes.map((e, i) => ({
          ordre: i + 1,
          acteCode: e.acteCode,
          dent: e.dent ? Number(e.dent) : null,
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
      dent: ['', Validators.pattern(DENT_FDI)],
    });
  }
}
