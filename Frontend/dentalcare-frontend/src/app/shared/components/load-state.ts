import { Component, Resource, computed, input } from '@angular/core';
import { messageErreur } from '../../core/services/api-error';
import { Icon } from './icon';

/** Loading and error states of a resource. Shows nothing once the data is there. */
@Component({
  selector: 'app-load-state',
  imports: [Icon],
  template: `
    @if (erreur(); as texte) {
      <div class="load-state error" role="alert">
        <app-icon name="triangle-alert" />
        <div>
          <b>{{ service() }} indisponible</b>
          <p>{{ texte }}</p>
        </div>
        <button type="button" class="btn btn-outline btn-sm" (click)="recharger()">
          <app-icon name="refresh-cw" />Réessayer
        </button>
      </div>
    } @else if (!source().hasValue()) {
      <p class="load-state" role="status">Chargement…</p>
    }
  `,
})
export class LoadState {
  readonly source = input.required<Resource<unknown> & { reload(): boolean }>();
  readonly service = input.required<string>();

  protected readonly erreur = computed(() => {
    const error = this.source().error();
    return error ? messageErreur(error) : null;
  });

  protected recharger() {
    this.source().reload();
  }
}
