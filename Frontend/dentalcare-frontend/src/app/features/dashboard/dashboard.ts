import { Component, inject, signal } from '@angular/core';
import { Title } from '@angular/platform-browser';
import { RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { AuthService } from '../../core/auth/auth.service';
import { API_GATEWAY_URL } from '../../core/services/api-config';
import { ApiClient } from '../../core/services/api-client';
import { personName } from '../../shared/util/format';
import { SERVICE_PAGES } from '../../shared/models/service-pages';

interface Indicator {
  label: string;
  path: string;
  link: string[];
  /** undefined = en cours, null = service indisponible */
  value: ReturnType<typeof signal<number | null | undefined>>;
}

@Component({
  selector: 'app-dashboard',
  imports: [MatButtonModule, RouterLink],
  template: `
    <header class="page-header">
      <div>
        <h1 class="page-title">Bonjour {{ name() }}</h1>
        <p class="muted">Voici l'activité de la clinique.</p>
      </div>
      <a mat-flat-button routerLink="/plans" [queryParams]="{ nouveau: 1 }">Nouveau plan de traitement</a>
    </header>

    <section class="indicators" aria-label="Indicateurs">
      @for (item of indicators; track item.path) {
        <a class="indicator" [routerLink]="item.link">
          <strong>{{ item.value() === undefined ? '…' : (item.value() ?? '–') }}</strong>
          <span>{{ item.label }}</span>
          @if (item.value() === null) {
            <small class="error">Service indisponible</small>
          }
        </a>
      }
    </section>

    <h2 class="section-title">Services</h2>
    <section class="grid">
      <a class="tile" routerLink="/plans">
        <h3>Plans de traitement</h3>
        <p>Créer, proposer et accepter un plan, puis réaliser ses étapes.</p>
        <small>plan-traitement</small>
      </a>
      <a class="tile" routerLink="/catalogue">
        <h3>Catalogue des actes</h3>
        <p>Durée, tarif et compétence requise pour chaque acte.</p>
        <small>plan-traitement</small>
      </a>
      @for (page of pages; track page.key) {
        <a class="tile" [routerLink]="['/services', page.key]">
          <h3>{{ page.title }}</h3>
          <p>{{ page.description }}</p>
          <small>{{ page.service }}</small>
        </a>
      }
    </section>
    <p class="source">Toutes les données passent par l'API Gateway ({{ gateway }}), avec votre token Keycloak.</p>
  `,
  styles: `
    .indicators, .grid { display: grid; gap: 1rem; }
    .indicators { grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); }
    .grid { grid-template-columns: repeat(auto-fill, minmax(240px, 1fr)); }
    .indicator, .tile {
      display: flex; flex-direction: column; padding: 1rem 1.1rem; border-radius: 12px;
      color: inherit; text-decoration: none; background: var(--mat-sys-surface-container-lowest);
      border: 1px solid var(--mat-sys-outline-variant);
    }
    .indicator:hover, .tile:hover { border-color: var(--mat-sys-primary); }
    .indicator:focus-visible, .tile:focus-visible { outline: 3px solid var(--mat-sys-primary); outline-offset: 2px; }
    .indicator strong { font: var(--mat-sys-headline-medium); color: var(--mat-sys-primary); }
    .tile h3 { margin: 0; font: var(--mat-sys-title-medium); }
    .tile p { margin: 0.35rem 0 0.75rem; color: var(--mat-sys-on-surface-variant); }
    .tile small { margin-top: auto; font: var(--mat-sys-label-small); color: var(--mat-sys-on-surface-variant); }
  `,
})
export class Dashboard {
  private readonly api = inject(ApiClient);
  private readonly auth = inject(AuthService);
  protected readonly gateway = inject(API_GATEWAY_URL);
  protected readonly pages = SERVICE_PAGES;
  protected readonly indicators: Indicator[] = [
    { label: 'Plans de traitement', path: '/api/plans', link: ['/plans'] },
    { label: 'Actes à planifier', path: '/api/rdv/a-planifier', link: ['/services', 'a-planifier'] },
    { label: 'Rendez-vous', path: '/api/rdv', link: ['/services', 'rendez-vous'] },
    { label: 'Suivis en alerte', path: '/api/suivis/alertes', link: ['/services', 'suivis-en-alerte'] },
    { label: 'Prothèses en retard', path: '/api/protheses/en-retard', link: ['/services', 'protheses-en-retard'] },
  ].map((item) => ({ ...item, value: signal<number | null | undefined>(undefined) }));

  constructor() {
    inject(Title).setTitle('Accueil · DentalCare');
    // Un appel par service : si l'un est arrêté, les autres chiffres s'affichent quand même
    for (const item of this.indicators) {
      this.api.get<unknown[]>(item.path).subscribe({
        next: (rows) => item.value.set(rows.length),
        error: () => item.value.set(null),
      });
    }
  }

  protected name(): string {
    return personName(`patient-${this.auth.username()}`);
  }
}
