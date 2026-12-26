import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { ApiClient } from '../../core/services/api-client';
import { describeHttpError } from '../../core/services/http-error';
import { codeLabel, formatCell, personName } from '../util/format';
import { StatusBadge } from './status-badge';

/** Réponse de dossier-medical (GET /api/dossiers/{id}), limitée aux champs affichés. */
interface Dossier {
  patientId: string;
  statutAllergies: string;
  groupeSanguin: string | null;
  allergies: { id: number; substance: string; severite: string; reaction: string | null }[];
  antecedents: { id: number; type: string; description: string; actif: boolean }[];
  consentements: { id: number; typeActe: string; statut: string; signeLe: string | null; expireLe: string | null }[];
}

/** Dossier médical complet, en lecture seule. */
@Component({
  selector: 'app-record-dialog',
  imports: [MatDialogModule, MatButtonModule, MatProgressBarModule, StatusBadge],
  template: `
    <h2 mat-dialog-title>{{ dossier() ? 'Dossier de ' + name(dossier()!.patientId) : 'Dossier médical' }}</h2>
    <mat-dialog-content>
      @if (dossier(); as d) {
        <p><app-status [value]="d.statutAllergies" /> Groupe sanguin : <strong>{{ d.groupeSanguin ?? 'non renseigné' }}</strong></p>

        <h3>Allergies</h3>
        <ul>
          @for (a of d.allergies; track a.id) {
            <li><strong>{{ a.substance }}</strong> · {{ label(a.severite) }}@if (a.reaction) {<br />{{ a.reaction }}}</li>
          } @empty {
            <li>Aucune allergie enregistrée.</li>
          }
        </ul>

        <h3>Antécédents</h3>
        <ul>
          @for (a of d.antecedents; track a.id) {
            <li><strong>{{ label(a.type) }}</strong> · {{ a.description }}{{ a.actif ? '' : ' (terminé)' }}</li>
          } @empty {
            <li>Aucun antécédent enregistré.</li>
          }
        </ul>

        <h3>Consentements</h3>
        <ul>
          @for (c of d.consentements; track c.id) {
            <li>
              <strong>{{ label(c.typeActe) }}</strong> <app-status [value]="c.statut" /><br />
              Signé le {{ date(c.signeLe, 'date') }}, valable jusqu'au {{ date(c.expireLe, 'date') }}
            </li>
          } @empty {
            <li>Aucun consentement enregistré.</li>
          }
        </ul>
      } @else if (error()) {
        <p class="notice error" role="alert">{{ error() }}</p>
      } @else {
        <mat-progress-bar mode="indeterminate" aria-label="Chargement du dossier" />
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Fermer</button>
    </mat-dialog-actions>
  `,
  styles: `
    mat-dialog-content { color: var(--mat-sys-on-surface); }
    h3 { margin: 1.25rem 0 0.25rem; font: var(--mat-sys-title-medium); }
    ul { list-style: none; margin: 0; padding: 0; }
    li { padding: 0.6rem 0; border-top: 1px solid var(--mat-sys-outline-variant); }
  `,
})
export class RecordDialog {
  protected readonly dossier = signal<Dossier | null>(null);
  protected readonly error = signal('');
  protected readonly name = personName;
  protected readonly label = codeLabel;
  protected readonly date = formatCell;

  constructor() {
    const id = inject<number>(MAT_DIALOG_DATA);
    inject(ApiClient)
      .get<Dossier>(`/api/dossiers/${id}`)
      .subscribe({
        next: (dossier) => this.dossier.set(dossier),
        error: (err: HttpErrorResponse) => this.error.set(describeHttpError(err)),
      });
  }
}
