import { Component, OnInit, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { Title } from '@angular/platform-browser';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { describeHttpError } from '../../core/services/http-error';
import { codeLabel } from '../../shared/util/format';
import { Acte } from './plan.models';
import { PlanService } from './plan.service';

@Component({
  selector: 'app-acte-catalogue',
  imports: [DecimalPipe, MatProgressBarModule],
  template: `
    <header class="page-header">
      <div>
        <h1 class="page-title">Catalogue des actes</h1>
        <p class="muted">Durée, tarif et compétence requise pour chaque acte.</p>
      </div>
    </header>
    @if (loading()) {
      <mat-progress-bar mode="indeterminate" aria-label="Chargement" />
    }
    @if (error()) {
      <p class="notice error" role="alert">{{ error() }}</p>
    } @else if (actes().length > 0) {
      <div class="table-wrap">
        <table class="data">
          <thead>
            <tr>
              <th scope="col">Acte</th><th scope="col">Code</th><th scope="col" class="num">Durée</th>
              <th scope="col" class="num">Tarif</th><th scope="col" class="num">Cicatrisation</th><th scope="col">Compétence</th>
            </tr>
          </thead>
          <tbody>
            @for (acte of actes(); track acte.code) {
              <tr>
                <td data-label="Acte">{{ acte.libelle }}</td>
                <td data-label="Code"><code>{{ acte.code }}</code></td>
                <td class="num" data-label="Durée">{{ acte.dureeMinutes }} min</td>
                <td class="num" data-label="Tarif">{{ acte.tarif | number: '1.2-2' }} TND</td>
                <td class="num" data-label="Cicatrisation">{{ acte.delaiCicatrisationJours ? acte.delaiCicatrisationJours + ' jours' : '–' }}</td>
                <td data-label="Compétence">{{ acte.competenceRequise ? label(acte.competenceRequise) : '–' }}</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    } @else if (!loading()) {
      <p class="notice muted">Le catalogue est vide.</p>
    }
    <p class="source">plan-traitement · <code>GET /api/actes-catalogue</code> via l'API Gateway</p>
  `,
})
export class ActeCatalogue implements OnInit {
  private readonly service = inject(PlanService);
  protected readonly actes = signal<Acte[]>([]);
  protected readonly error = signal('');
  protected readonly loading = signal(true);
  protected readonly label = codeLabel;

  private readonly title = inject(Title);

  ngOnInit(): void {
    this.title.setTitle('Catalogue des actes · DentalCare');
    this.service.catalogue().subscribe({
      next: (actes) => {
        this.actes.set(actes);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(describeHttpError(err));
        this.loading.set(false);
      },
    });
  }
}
