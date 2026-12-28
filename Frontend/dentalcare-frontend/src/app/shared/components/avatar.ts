import { Component, computed, input } from '@angular/core';
import { initiales } from '../labels';

const COULEURS = ['', 'green', 'purple', 'orange'];

@Component({
  selector: 'app-avatar',
  template: `<span class="avatar-initial" [class]="couleur()" aria-hidden="true">{{
    texte()
  }}</span>`,
})
export class Avatar {
  readonly personne = input.required<string | null>();

  protected readonly texte = computed(() => initiales(this.personne()));
  /** Same person, same colour, on every screen. */
  protected readonly couleur = computed(() => {
    const somme = [...(this.personne() ?? '')].reduce((total, c) => total + c.charCodeAt(0), 0);
    return COULEURS[somme % COULEURS.length];
  });
}
