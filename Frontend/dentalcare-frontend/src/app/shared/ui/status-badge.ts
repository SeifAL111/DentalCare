import { Component, computed, input } from '@angular/core';
import { statutLabel, statutTone } from '../util/format';

/** Pastille colorée pour un statut : <app-status value="ACCEPTE" /> */
@Component({
  selector: 'app-status',
  template: `<span class="status" [class]="tone()">{{ label() }}</span>`,
  styles: `
    .status {
      display: inline-block;
      padding: 0.15rem 0.6rem;
      border-radius: 999px;
      font: var(--mat-sys-label-medium);
      white-space: nowrap;
      background: #e8ecef;
      color: #3c474d;
    }
    .info { background: #d9e8fb; color: #0d4a87; }
    .success { background: #d8f0de; color: #14592b; }
    .warning { background: #fdebc8; color: #6d4300; }
    .danger { background: #fbdcd9; color: #8c1d18; }
  `,
})
export class StatusBadge {
  readonly value = input.required<string>();
  protected readonly label = computed(() => statutLabel(this.value()));
  protected readonly tone = computed(() => statutTone(this.value()));
}
