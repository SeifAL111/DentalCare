import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MatCardModule } from '@angular/material/card';
import { MatButtonModule } from '@angular/material/button';
import { AuthService } from '../../core/auth/auth.service';
import { SERVICE_PAGES } from '../../shared/models/service-pages';

@Component({
  selector: 'app-dashboard',
  imports: [MatCardModule, MatButtonModule, RouterLink],
  template: `
    <h1 class="page-title">Bonjour {{ auth.username() }}</h1>
    <p class="muted">
      Toutes les données passent par l'API Gateway (http://localhost:8080), avec votre token Keycloak.
    </p>

    <section class="grid">
      <mat-card appearance="outlined">
        <mat-card-header>
          <mat-card-title>Plans de traitement</mat-card-title>
          <mat-card-subtitle>plan-traitement</mat-card-subtitle>
        </mat-card-header>
        <mat-card-content>Créer, proposer, accepter un plan et réaliser ses étapes.</mat-card-content>
        <mat-card-actions>
          <a mat-button routerLink="/plans">Ouvrir</a>
          <a mat-button routerLink="/catalogue">Catalogue</a>
        </mat-card-actions>
      </mat-card>

      @for (page of pages; track page.key) {
        <mat-card appearance="outlined">
          <mat-card-header>
            <mat-card-title>{{ page.title }}</mat-card-title>
            <mat-card-subtitle>{{ page.service }}</mat-card-subtitle>
          </mat-card-header>
          <mat-card-content><code>GET {{ page.path }}</code></mat-card-content>
          <mat-card-actions>
            <a mat-button [routerLink]="['/services', page.key]">Ouvrir</a>
          </mat-card-actions>
        </mat-card>
      }
    </section>
  `,
  styles: `
    .grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
      gap: 1rem;
    }
  `,
})
export class Dashboard {
  protected readonly auth = inject(AuthService);
  protected readonly pages = SERVICE_PAGES;
}
