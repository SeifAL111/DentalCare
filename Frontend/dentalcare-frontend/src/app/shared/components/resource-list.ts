import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { JsonPipe } from '@angular/common';
import { ApiClient } from '../../core/services/api-client';
import { describeHttpError } from '../../core/services/http-error';
import { SERVICE_PAGES } from '../models/service-pages';

type Row = Record<string, unknown>;

/** Affiche en tableau la réponse JSON d'un endpoint GET d'un microservice. */
@Component({
  selector: 'app-resource-list',
  imports: [JsonPipe],
  template: `
    @if (page(); as p) {
      <h1 class="page-title">{{ p.title }}</h1>
      <p class="muted">{{ p.service }} · <code>GET {{ p.path }}</code> via l'API Gateway</p>

      @if (loading()) {
        <p>Chargement…</p>
      } @else if (error()) {
        <p class="error">{{ error() }}</p>
      } @else if (rows().length === 0) {
        <p class="muted">Aucune donnée.</p>
      } @else {
        <table class="data">
          <thead>
            <tr>
              @for (col of columns(); track col) {
                <th>{{ col }}</th>
              }
            </tr>
          </thead>
          <tbody>
            @for (row of rows(); track $index) {
              <tr>
                @for (col of columns(); track col) {
                  <td>{{ isObject(row[col]) ? (row[col] | json) : row[col] }}</td>
                }
              </tr>
            }
          </tbody>
        </table>
      }
    } @else {
      <p class="error">Page inconnue.</p>
    }
  `,
})
export class ResourceList {
  private readonly api = inject(ApiClient);

  /** Paramètre de route :key */
  readonly key = input.required<string>();

  protected readonly page = computed(() => SERVICE_PAGES.find((p) => p.key === this.key()));
  protected readonly rows = signal<Row[]>([]);
  protected readonly loading = signal(false);
  protected readonly error = signal('');
  protected readonly columns = computed(() => {
    const cols = new Set<string>();
    this.rows().slice(0, 20).forEach((r) => Object.keys(r).forEach((k) => cols.add(k)));
    return [...cols].slice(0, 8);
  });

  constructor() {
    effect(() => {
      const p = this.page();
      if (p) {
        this.load(p.path);
      }
    });
  }

  protected isObject(value: unknown): boolean {
    return value !== null && typeof value === 'object';
  }

  private load(path: string): void {
    this.loading.set(true);
    this.error.set('');
    this.api.get<unknown>(path).subscribe({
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
