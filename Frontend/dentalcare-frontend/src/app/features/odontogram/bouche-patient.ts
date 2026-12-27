import { Component, computed, effect, inject, input, model, signal } from '@angular/core';
import { ApiClient } from '../../core/services/api-client';
import { codeLabel } from '../../shared/util/format';
import { Etape } from '../treatment-plans/plan.models';
import { ArcadeDentaire } from './arcade-dentaire';
import { Odontogramme, dentsDuPatient } from './dents';

/** L'arcade d'un patient : lit son odontogramme et y ajoute les étapes de ses plans. */
@Component({
  selector: 'app-bouche-patient',
  imports: [ArcadeDentaire],
  template: `
    <app-arcade-dentaire [dents]="dents()" [(choisie)]="choisie" [allumage]="allumage()" [aide]="aide()" />
    @if (indisponible()) {
      <p class="error" role="status">Odontogramme indisponible : seules les étapes du plan sont affichées.</p>
    }
  `,
})
export class BouchePatient {
  private readonly api = inject(ApiClient);

  readonly patientId = input<string | null>(null);
  readonly etapes = input<Pick<Etape, 'acteCode' | 'dent' | 'statut'>[]>([]);
  /** Nom d'un acte ; le catalogue donne un libellé plus précis que le code. */
  readonly acte = input<(code: string) => string>(codeLabel);
  readonly allumage = input(false);
  readonly aide = input('Choisissez une dent pour lire son état.');
  readonly choisie = model<number | null>(null);

  private readonly bouche = signal<Odontogramme['dents']>([]);
  protected readonly indisponible = signal(false);
  protected readonly dents = computed(() => dentsDuPatient(this.bouche(), this.etapes(), this.acte()));

  constructor() {
    effect((onCleanup) => {
      const patientId = this.patientId();
      this.bouche.set([]);
      this.indisponible.set(false);
      if (!patientId) return;
      const lecture = this.api.get<Odontogramme>(`/api/odontogrammes/${encodeURIComponent(patientId)}`).subscribe({
        next: (odontogramme) => this.bouche.set(odontogramme.dents),
        error: () => this.indisponible.set(true),
      });
      onCleanup(() => lecture.unsubscribe());
    });
  }
}
