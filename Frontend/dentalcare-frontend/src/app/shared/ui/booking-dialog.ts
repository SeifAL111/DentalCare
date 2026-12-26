import { formatDate } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialog, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { ApiClient } from '../../core/services/api-client';
import { describeHttpError } from '../../core/services/http-error';
import { codeLabel, personName } from '../util/format';

export interface BookingData {
  patientId: string;
  acteCode: string;
  /** Étape du plan : distingue deux actes identiques. */
  etapePlanId?: number | null;
}

/** Créneau libre renvoyé par agenda-clinique (GET /api/creneaux). */
interface Creneau {
  praticienId: string;
  fauteuilId: number;
  fauteuilNumero: string;
  debut: string;
}

/** Choix d'un créneau puis réservation. Se ferme avec le message de confirmation. */
@Component({
  selector: 'app-booking-dialog',
  imports: [MatDialogModule, MatButtonModule, MatProgressBarModule],
  template: `
    <h2 mat-dialog-title>Prendre rendez-vous</h2>
    <mat-dialog-content>
      <p class="who"><strong>{{ acte }}</strong> · {{ name(data.patientId) }}</p>
      <label class="date">
        À partir du
        <input type="date" [min]="today" [value]="from()" (change)="changeDate($any($event.target).value)" />
      </label>

      @if (error()) {
        <p class="notice error" role="alert">{{ error() }}</p>
      }
      @if (loading()) {
        <mat-progress-bar mode="indeterminate" aria-label="Chargement des créneaux" />
      } @else if (slots().length > 0) {
        <h3>{{ dayLabel() }}</h3>
        @for (group of groups(); track group.praticienId) {
          <p class="muted">{{ name(group.praticienId) }}</p>
          <div class="slots">
            @for (slot of group.slots; track slot.debut) {
              <button type="button" class="slot" [attr.aria-pressed]="slot === selected()" (click)="selected.set(slot)">
                {{ slot.debut.slice(11, 16) }}
              </button>
            }
          </div>
        }
      } @else if (loaded()) {
        <p class="notice muted">Aucun créneau libre dans les 7 jours. Choisissez une autre date.</p>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Annuler</button>
      <button mat-flat-button (click)="book()" [disabled]="!selected() || busy()">Réserver</button>
    </mat-dialog-actions>
  `,
  styles: `
    .who { margin: 0 0 1rem; color: var(--mat-sys-on-surface); }
    .date { display: flex; flex-wrap: wrap; align-items: center; gap: 0.75rem; margin-bottom: 1rem; }
    .date input {
      font: inherit; color: var(--mat-sys-on-surface); padding: 0.55rem 0.75rem; border-radius: 8px;
      border: 1px solid var(--mat-sys-outline); background: var(--mat-sys-surface-container-lowest);
    }
    h3 { margin: 0; font: var(--mat-sys-title-medium); color: var(--mat-sys-on-surface); }
    h3::first-letter { text-transform: uppercase; }
    .muted { margin: 0.75rem 0 0.4rem; }
    .slots { display: grid; grid-template-columns: repeat(auto-fill, minmax(72px, 1fr)); gap: 0.4rem; }
    .slot {
      font: inherit; min-height: 40px; border-radius: 8px; cursor: pointer; color: var(--mat-sys-on-surface);
      border: 1px solid var(--mat-sys-outline-variant); background: var(--mat-sys-surface-container-lowest);
    }
    .slot:hover { border-color: var(--mat-sys-primary); }
    .slot:focus-visible { outline: 2px solid var(--mat-sys-primary); outline-offset: 2px; }
    .slot[aria-pressed='true'] {
      background: var(--mat-sys-primary); border-color: var(--mat-sys-primary); color: var(--mat-sys-on-primary);
    }
  `,
})
export class BookingDialog {
  private readonly api = inject(ApiClient);
  private readonly ref = inject<MatDialogRef<BookingDialog, string>>(MatDialogRef);
  protected readonly data = inject<BookingData>(MAT_DIALOG_DATA);

  protected readonly name = personName;
  protected readonly acte = codeLabel(this.data.acteCode);
  protected readonly today = formatDate(new Date(), 'yyyy-MM-dd', 'en');
  protected readonly from = signal(this.today);
  protected readonly slots = signal<Creneau[]>([]);
  protected readonly selected = signal<Creneau | null>(null);
  protected readonly loading = signal(false);
  protected readonly loaded = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  protected readonly dayLabel = computed(() => day(this.slots()[0].debut));
  protected readonly groups = computed(() =>
    [...new Set(this.slots().map((s) => s.praticienId))]
      .sort()
      .map((praticienId) => ({ praticienId, slots: this.slots().filter((s) => s.praticienId === praticienId) })),
  );

  constructor() {
    this.load();
  }

  static open(dialog: MatDialog, data: BookingData) {
    return dialog.open<BookingDialog, BookingData, string>(BookingDialog, { data, width: '560px' }).afterClosed();
  }

  protected changeDate(date: string): void {
    this.from.set(date || this.today);
    this.error.set('');
    this.load();
  }

  protected book(): void {
    const slot = this.selected();
    if (!slot || this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    const { patientId, acteCode, etapePlanId } = this.data;
    const { praticienId, fauteuilId, debut } = slot;
    this.api.post('/api/rdv', { patientId, acteCode, praticienId, fauteuilId, debut, etapePlanId }).subscribe({
      next: () => this.ref.close(`Rendez-vous réservé : ${this.acte}, ${day(debut)} à ${debut.slice(11, 16)}.`),
      error: (err: HttpErrorResponse) => {
        this.busy.set(false);
        if (err.status === 409) {
          this.error.set(`${err.error?.message ?? 'Ce créneau vient d’être pris'}. Choisissez un autre créneau.`);
          this.load();
        } else {
          this.error.set(describe(err));
        }
      },
    });
  }

  /** Cherche sur 7 jours et garde le premier jour qui a des créneaux libres. */
  private load(): void {
    this.loading.set(true);
    this.selected.set(null);
    const acte = encodeURIComponent(this.data.acteCode);
    this.api.get<Creneau[]>(`/api/creneaux?acte=${acte}&date=${this.from()}&jours=7`).subscribe({
      next: (slots) => {
        this.slots.set(slots.filter((s) => s.debut.slice(0, 10) === slots[0].debut.slice(0, 10)));
        this.loaded.set(true);
        this.loading.set(false);
      },
      error: (err: HttpErrorResponse) => {
        this.slots.set([]);
        this.loaded.set(false);
        this.loading.set(false);
        this.error.set(describe(err));
      },
    });
  }
}

function day(date: string): string {
  return formatDate(date, 'EEEE d MMMM', 'fr');
}

/** Un service arrêté donne 503, ou 500 tant que la Gateway ne sait pas encore qu'il est arrêté. */
function describe(err: HttpErrorResponse): string {
  return err.status >= 500
    ? 'L’agenda est indisponible pour le moment. Réessayez dans quelques secondes.'
    : describeHttpError(err);
}
