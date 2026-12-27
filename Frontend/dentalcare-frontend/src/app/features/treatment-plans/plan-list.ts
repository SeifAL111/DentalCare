import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormArray, FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Title } from '@angular/platform-browser';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { describeHttpError } from '../../core/services/http-error';
import { StatusBadge } from '../../shared/ui/status-badge';
import { personName } from '../../shared/util/format';
import { BouchePatient } from '../odontogram/bouche-patient';
import { NoteDialog } from '../coordination/note-dialog';
import { Acte, Plan, StatutEtape } from './plan.models';
import { PlanService } from './plan.service';

/** Numérotation FDI des dents adultes : quadrant 1 à 4, dent 1 à 8. */
const DENT_FDI = /^[1-4][1-8]$/;
const dentValide = (dent?: string) => (dent && DENT_FDI.test(dent) ? Number(dent) : null);

@Component({
  selector: 'app-plan-list',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    DatePipe,
    DecimalPipe,
    MatButtonModule,
    BouchePatient,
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
      <div class="actions">
        <button mat-stroked-button type="button" (click)="depuisUneNote()">À partir d’une note</button>
        <button [matButton]="formOpen() ? 'outlined' : 'filled'" type="button" (click)="formOpen.set(!formOpen())" [attr.aria-expanded]="formOpen()">
          {{ formOpen() ? 'Fermer le formulaire' : 'Nouveau plan' }}
        </button>
      </div>
    </header>

    @if (formOpen()) {
      <section class="panel" aria-label="Nouveau plan">
        <form [formGroup]="form" (ngSubmit)="create()">
          <h2 class="section-title">Nouveau plan de traitement</h2>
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

          <app-bouche-patient [patientId]="patientConnu()" [etapes]="etapesChoisies()" [aide]="aide()"
                              [choisie]="dentActive()" (choisieChange)="choisirDent($event)" />

          <div formArrayName="etapes" class="etapes">
            @for (etape of etapes.controls; track etape; let i = $index) {
              <div class="row" [class.active]="i === etapeActive()" [formGroupName]="i" (focusin)="etapeActive.set(i)">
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

    @if (loading() && plans().length === 0) {
      <div class="attente" role="status" aria-label="Chargement"></div>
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
                <td data-label="Avancement">
                  <span class="avancement" aria-hidden="true">
                    @for (etape of plan.etapes; track etape.id) {
                      <i [class.faite]="etape.statut === 'REALISEE'"></i>
                    }
                  </span>
                  {{ done(plan) }} / {{ plan.etapes.length }} étape{{ plan.etapes.length > 1 ? 's' : '' }}
                </td>
                <td class="num" data-label="Devis">{{ plan.devis ? (plan.devis.montantTotal | number: '1.2-2') + ' TND' : '–' }}</td>
                <td data-label="Créé le">{{ plan.creeLe | date: 'd MMM yyyy, HH:mm' }}</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    } @else if (!loading()) {
      <p class="notice vide">
        {{ filtered() ? 'Aucun plan pour ce patient. Videz le champ puis cliquez sur « Filtrer » pour tout revoir.'
                      : "Aucun plan pour l'instant. Utilisez « Nouveau plan » pour en créer un." }}
      </p>
    }
    <p class="source">plan-traitement · <code>GET /api/plans</code> via l'API Gateway</p>
  `,
  styles: `
    .actions { display: flex; flex-wrap: wrap; gap: 0.75rem; }
    .panel { margin-bottom: 2.5rem; }
    .patient { width: min(100%, 340px); margin-bottom: 0.75rem; }
    .etapes { margin-top: 1.25rem; }
    .row { display: flex; flex-wrap: wrap; gap: 0.75rem; align-items: baseline; padding-left: 0.75rem; border-left: 4px solid transparent; }
    .row.active { border-left-color: var(--bleu); }
    .ordre { width: 1.25rem; font-size: 1.25rem; font-weight: 700; }
    .acte { flex: 1 1 220px; max-width: 420px; }
    .dent { width: 160px; }
    .submit {
      display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 1rem;
      margin-top: 1rem; padding-top: 1rem; border-top: 1px solid var(--filet);
    }
    .submit strong { font-size: 1.25rem; }
    .filter { display: flex; flex-wrap: wrap; gap: 0.75rem; align-items: center; margin-bottom: 1.25rem; }
    .avancement { display: inline-flex; gap: 3px; margin-right: 0.5rem; vertical-align: middle; }
    .avancement i { width: 1.25rem; height: 0.4rem; background: var(--filet); }
    .avancement .faite { background: var(--realise); }
    td a { font-weight: 650; }
  `,
})
export class PlanList implements OnInit {
  private readonly service = inject(PlanService);
  private readonly router = inject(Router);
  private readonly dialog = inject(MatDialog);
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

  /** La proposition s'approuve sur la page « Propositions ». */
  protected depuisUneNote(): void {
    this.dialog.open<NoteDialog, void, boolean>(NoteDialog, { width: '520px', maxWidth: '95vw' })
      .afterClosed()
      .subscribe((ok) => ok && this.router.navigate(['/services/propositions']));
  }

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

  /** L'étape en cours de saisie : c'est elle qui reçoit la dent choisie sur l'arcade. */
  protected readonly etapeActive = signal(0);
  protected readonly aide = computed(() => `Choisissez la dent de l'étape ${this.etapeActive() + 1}.`);
  protected readonly dentActive = computed(() => dentValide(this.formValue().etapes?.[this.etapeActive()]?.dent));
  protected readonly etapesChoisies = computed(() =>
    (this.formValue().etapes ?? []).map((etape) => ({
      acteCode: etape.acteCode || 'ACTE_A_CHOISIR',
      dent: dentValide(etape.dent),
      statut: 'PLANIFIEE' as StatutEtape,
    })),
  );
  /** L'odontogramme n'est lu que pour un patient qui existe, pas à chaque lettre tapée. */
  protected readonly patientConnu = computed(() => {
    const id = this.formValue().patientId?.trim() ?? '';
    return this.patients().includes(id) ? id : null;
  });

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
        this.plans.set([...plans].sort((a, b) => b.id - a.id)); // le plus récent en premier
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
    this.etapeActive.set(this.etapes.length - 1);
  }

  protected choisirDent(dent: number | null): void {
    this.etapes.at(this.etapeActive()).patchValue({ dent: dent ? String(dent) : '' });
  }

  removeEtape(index: number): void {
    this.etapes.removeAt(index);
    this.etapeActive.set(Math.min(this.etapeActive(), this.etapes.length - 1));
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
