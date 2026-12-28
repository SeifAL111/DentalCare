import { Component, computed, input } from '@angular/core';
import { libelle, tonDe } from '../labels';

@Component({
  selector: 'app-status',
  template: `<span class="badge-status" [class]="ton()">{{ texte() }}</span>`,
})
export class StatusBadge {
  readonly code = input.required<string>();

  protected readonly texte = computed(() => libelle(this.code()));
  protected readonly ton = computed(() => tonDe(this.code()));
}
