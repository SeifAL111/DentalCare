import { Component, OnInit, inject, signal } from '@angular/core';
import { describeHttpError } from '../../core/services/http-error';
import { Acte } from './plan.models';
import { PlanService } from './plan.service';

@Component({
  selector: 'app-acte-catalogue',
  template: `
    <h1 class="page-title">Catalogue des actes</h1>
    <p class="muted">plan-traitement · <code>GET /api/actes-catalogue</code> via l'API Gateway</p>
    @if (error()) {
      <p class="error">{{ error() }}</p>
    }
    <table class="data">
      <thead>
        <tr><th>Code</th><th>Libellé</th><th>Durée (min)</th><th>Tarif (TND)</th><th>Cicatrisation (jours)</th><th>Compétence</th></tr>
      </thead>
      <tbody>
        @for (acte of actes(); track acte.code) {
          <tr>
            <td>{{ acte.code }}</td>
            <td>{{ acte.libelle }}</td>
            <td>{{ acte.dureeMinutes }}</td>
            <td>{{ acte.tarif }}</td>
            <td>{{ acte.delaiCicatrisationJours ?? '-' }}</td>
            <td>{{ acte.competenceRequise ?? '-' }}</td>
          </tr>
        }
      </tbody>
    </table>
  `,
})
export class ActeCatalogue implements OnInit {
  private readonly service = inject(PlanService);
  protected readonly actes = signal<Acte[]>([]);
  protected readonly error = signal('');

  ngOnInit(): void {
    this.service.catalogue().subscribe({
      next: (actes) => this.actes.set(actes),
      error: (err) => this.error.set(describeHttpError(err)),
    });
  }
}
