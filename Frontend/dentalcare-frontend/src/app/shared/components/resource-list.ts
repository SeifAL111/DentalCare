import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { Title } from '@angular/platform-browser';
import { RouterLink } from '@angular/router';
import { Subscription } from 'rxjs';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { AuthService } from '../../core/auth/auth.service';
import { ApiClient } from '../../core/services/api-client';
import { describeHttpError } from '../../core/services/http-error';
import { MessageDialog } from '../../features/coordination/message-dialog';
import { ReponseDialog } from '../../features/follow-up/reponse-dialog';
import { VerificationDialog } from '../../features/follow-up/verification-dialog';
import { CommandeDialog } from '../../features/laboratory/commande-dialog';
import { ActeDialog } from '../../features/odontogram/acte-dialog';
import { Column, FormButton, RowAction, SERVICE_PAGES } from '../models/service-pages';
import { BookingDialog } from '../ui/booking-dialog';
import { ConfirmDialog } from '../ui/confirm-dialog';
import { RecordDialog } from '../ui/record-dialog';
import { StatusBadge } from '../ui/status-badge';
import { formatCell, statutLabel } from '../util/format';

type Row = Record<string, unknown>;

const FORMULAIRES = { acte: ActeDialog, reponse: ReponseDialog, verification: VerificationDialog, commande: CommandeDialog, message: MessageDialog };

/** Affiche en tableau la réponse JSON d'un endpoint GET d'un microservice. */
@Component({
  selector: 'app-resource-list',
  imports: [RouterLink, MatButtonModule, MatFormFieldModule, MatInputModule, StatusBadge],
  template: `
    @if (page(); as p) {
      <header class="page-header">
        <div>
          <h1 class="page-title">{{ p.title }}</h1>
          <p class="muted">{{ p.description }}</p>
        </div>
        <div class="row-actions">
          @if (auth.isEquipe() && p.create; as create) {
            <button mat-flat-button type="button" (click)="openForm(create)">{{ create.label }}</button>
          }
          <button mat-stroked-button type="button" (click)="load(p.path)" [disabled]="loading()">Actualiser</button>
        </div>
      </header>

      @if (loading() && rows().length === 0) {
        <div class="attente" role="status" aria-label="Chargement"></div>
      }
      @if (done()) {
        <p class="notice" role="status">{{ done() }}</p>
      }
      @if (error()) {
        <p class="notice error" role="alert">{{ error() }}</p>
      }
      @if (rows().length > 0) {
        <mat-form-field appearance="outline" subscriptSizing="dynamic" class="search">
          <mat-label>Rechercher dans la liste</mat-label>
          <input matInput type="search" [value]="search()" (input)="search.set($any($event.target).value)" />
        </mat-form-field>
        <div class="table-wrap" [class.large]="columns().length > 8">
          <table class="data">
            <thead>
              <tr>
                @for (col of columns(); track col.key) {
                  <th scope="col">{{ col.label }}</th>
                }
                @if (hasActions()) {
                  <th scope="col">Action</th>
                }
              </tr>
            </thead>
            <tbody>
              @for (row of visibleRows(); track $index) {
                <tr>
                  @for (col of columns(); track col.key) {
                    <td [attr.data-label]="col.label">
                      @if (col.badge && row[col.key]) {
                        <app-status [value]="col.badge" />
                      } @else if (col.type === 'status' && row[col.key]) {
                        <app-status [value]="$any(row[col.key])" />
                      } @else {
                        {{ text(row, col) }}
                      }
                    </td>
                  }
                  @if (hasActions()) {
                    <td>
                      <div class="row-actions">
                        @if (p.booking) {
                          <button mat-stroked-button type="button" (click)="book(row)">Prendre rendez-vous</button>
                        }
                        @if (p.record) {
                          <button mat-stroked-button type="button" (click)="openRecord(row)">Ouvrir</button>
                        }
                        @for (form of formsFor(row); track form.label) {
                          <button mat-stroked-button type="button" (click)="openForm(form, row)">{{ form.label }}</button>
                        }
                        @for (action of actionsFor(row); track action.label) {
                          <button mat-stroked-button type="button" (click)="run(action, row)" [disabled]="busy()">{{ action.label }}</button>
                        }
                      </div>
                    </td>
                  }
                </tr>
              } @empty {
                <tr><td [attr.colspan]="columns().length + (hasActions() ? 1 : 0)" class="muted">Aucun résultat pour « {{ search() }} ».</td></tr>
              }
            </tbody>
          </table>
        </div>
      } @else if (!loading() && !error()) {
        <p class="notice vide">{{ p.empty }}</p>
      }
      <p class="source">{{ p.service }} · <code>GET {{ p.path }}</code> via l'API Gateway</p>
    } @else {
      <h1 class="page-title">Page inconnue</h1>
      <p>Cette adresse ne correspond à aucune page. <a routerLink="/">Retour à l'accueil</a></p>
    }
  `,
  styles: `
    .row-actions { display: flex; flex-wrap: wrap; gap: 0.5rem; }
    .row-actions button { white-space: nowrap; }
    @media (min-width: 961px) { td .row-actions { flex-wrap: nowrap; } }
    /* Beaucoup de colonnes : les boutons l'un sous l'autre, pour laisser la place au texte */
    .large td .row-actions { flex-direction: column; align-items: stretch; }
    td .row-actions { --mat-button-outlined-container-height: 36px; --mat-button-outlined-horizontal-padding: 12px; }
    .search { width: min(100%, 340px); margin-bottom: 1rem; }
  `,
})
export class ResourceList {
  private readonly api = inject(ApiClient);
  protected readonly auth = inject(AuthService);
  private readonly dialog = inject(MatDialog);
  private readonly title = inject(Title);
  private request?: Subscription;

  /** Paramètre de route :key */
  readonly key = input.required<string>();

  protected readonly page = computed(() => SERVICE_PAGES.find((p) => p.key === this.key()));
  protected readonly rows = signal<Row[]>([]);
  protected readonly loading = signal(false);
  protected readonly error = signal('');
  protected readonly search = signal('');
  protected readonly done = signal('');
  protected readonly busy = signal(false);
  protected readonly hasActions = computed(() => {
    const p = this.page();
    return !this.auth.isPatient() && !!(p?.booking || p?.record || p?.actions || p?.forms);
  });

  /** Colonnes déclarées dans SERVICE_PAGES, limitées à celles que le service renvoie. */
  protected readonly columns = computed<Column[]>(() =>
    (this.page()?.columns ?? []).filter((col) => this.rows().some((row) => col.key in row)),
  );
  protected readonly visibleRows = computed(() => {
    const words = this.search().trim().toLowerCase();
    return words
      ? this.rows().filter((row) =>
          this.columns().some((col) => this.text(row, col).toLowerCase().includes(words)),
        )
      : this.rows();
  });

  constructor() {
    effect(() => {
      const p = this.page();
      this.title.setTitle(`${p?.title ?? 'Page inconnue'} · DentalCare`);
      if (p) {
        this.rows.set([]);
        this.search.set('');
        this.done.set('');
        this.load(p.path);
      }
    });
  }

  protected text(row: Row, col: Column): string {
    const value = row[col.key];
    if (col.badge) return value ? statutLabel(col.badge) : '–';
    return col.type === 'status' ? (value ? statutLabel(String(value)) : '–') : formatCell(value, col.type);
  }

  protected actionsFor(row: Row): RowAction[] {
    return (this.page()?.actions ?? []).filter((action) => [action.statut].flat().includes(String(row['statut'])));
  }

  protected formsFor(row: Row): FormButton[] {
    return (this.page()?.forms ?? []).filter((form) => form.statuts?.includes(String(row['statut'])));
  }

  /** Le formulaire se ferme avec un message si l'enregistrement a réussi. */
  protected openForm(button: FormButton, row?: Row): void {
    this.dialog
      .open<unknown, Row | undefined, string>(FORMULAIRES[button.form], {
        data: row,
        width: button.form === 'acte' ? '760px' : '480px', // l'arcade a besoin de place
        maxWidth: '95vw',
      })
      .afterClosed()
      .subscribe((message) => {
        if (message) {
          this.done.set(message);
          this.load(this.page()!.path);
        }
      });
  }

  protected openRecord(row: Row): void {
    this.dialog.open(RecordDialog, { data: row['id'], width: '560px' });
  }

  protected run(action: RowAction, row: Row): void {
    const { title, label } = action;
    // La personne qui approuve lit d'abord ce que le patient va recevoir
    const message = action.message && row[action.message];
    const text = message ? `${action.text} Message pour le patient : « ${message} »` : action.text;
    this.dialog
      .open(ConfirmDialog, { data: { title, text, action: label } })
      .afterClosed()
      .subscribe((ok) => ok && this.send(action, row));
  }

  private send(action: RowAction, row: Row): void {
    if (this.busy()) return;
    this.busy.set(true);
    this.done.set('');
    this.error.set('');
    this.api.patch(action.path(row['id']), {}).subscribe({
      next: () => {
        this.busy.set(false);
        this.done.set(action.done);
        this.load(this.page()!.path);
      },
      error: (err) => {
        this.busy.set(false);
        this.error.set(describeHttpError(err));
      },
    });
  }

  protected book(row: Row): void {
    const data = {
      patientId: String(row['patientId']),
      acteCode: String(row['acteCode']),
      etapePlanId: row['etapeId'] as number | null,
    };
    BookingDialog.open(this.dialog, data).subscribe((message) => {
      if (message) {
        this.done.set(message);
        this.load(this.page()!.path);
      }
    });
  }

  protected load(path: string): void {
    // Changement de page rapide : la réponse de l'ancienne page ne doit pas s'afficher
    this.request?.unsubscribe();
    this.loading.set(true);
    this.error.set('');
    // Un patient demande ses propres données ; sans ce paramètre, le service répond 403
    const url = this.auth.isPatient() ? `${path}?patientId=${encodeURIComponent(this.auth.username())}` : path;
    this.request = this.api.get<unknown>(url).subscribe({
      next: (data) => {
        this.rows.set(toRows(data));
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(describeHttpError(err));
        this.rows.set([]);
        this.loading.set(false);
      },
    });
  }
}

/**
 * Accepte une liste, une page de résultats ou un objet seul.
 * La page s'appelle « contenu » dans dossier-medical et « content » dans Spring Data.
 */
function toRows(data: unknown): Row[] {
  if (Array.isArray(data)) {
    return data as Row[];
  }
  if (data && typeof data === 'object') {
    const page = data as { contenu?: unknown; content?: unknown };
    const elements = page.contenu ?? page.content;
    return Array.isArray(elements) ? (elements as Row[]) : [data as Row];
  }
  return [];
}
