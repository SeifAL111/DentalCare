import { Component, computed, input } from '@angular/core';
import { statutLabel, statutTone } from '../util/format';

/** Statut : un point de couleur et le mot : <app-status value="ACCEPTE" /> */
@Component({
  selector: 'app-status',
  template: `<span class="status" [class]="tone()">{{ label() }}</span>`,
  styles: `
    .status { white-space: nowrap; }
    .status::before {
      content: ''; display: inline-block; width: 0.6rem; height: 0.6rem; margin-right: 0.45rem;
      border-radius: 50%; background: #748791;
    }
    .info::before { background: var(--bleu); }
    .success::before { background: var(--realise); }
    .warning::before { background: var(--gencive); }
    .danger { color: var(--alerte); }
    .danger::before { background: var(--alerte); }
  `,
})
export class StatusBadge {
  readonly value = input.required<string>();
  protected readonly label = computed(() => statutLabel(this.value()));
  protected readonly tone = computed(() => statutTone(this.value()));
}
