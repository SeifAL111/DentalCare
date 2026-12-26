import { Component, effect, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { AuthService } from '../../core/auth/auth.service';
import { describeHttpError } from '../../core/services/http-error';
import { Echeance, Etape, Facture, Plan } from './plan.models';
import { PlanService } from './plan.service';

@Component({
  selector: 'app-plan-detail',
  imports: [RouterLink, DatePipe, MatButtonModule, MatCardModule],
  template: `
    <a mat-button routerLink="/plans">← Retour aux plans</a>

    @if (plan(); as p) {
      <h1 class="page-title">Plan n° {{ p.id }} · {{ p.patientId }}</h1>
      <p>Statut : <strong>{{ p.statut }}</strong> · devis : {{ p.devis?.montantTotal ?? '-' }} TND</p>

      <div class="actions">
        @if (p.statut === 'BROUILLON') {
          <button mat-flat-button (click)="transition('proposer')">Proposer au patient</button>
        }
        @if (p.statut === 'PROPOSE') {
          <button mat-flat-button (click)="transition('accepter')">Accepter (publie « plan.accepte »)</button>
        }
        @if (p.statut === 'ACCEPTE') {
          <button mat-flat-button (click)="transition('demarrer')">Démarrer</button>
        }
        @if (p.statut !== 'TERMINE' && p.statut !== 'ABANDONNE') {
          <button mat-stroked-button (click)="transition('abandonner')">Abandonner</button>
        }
        <button mat-stroked-button class="danger" (click)="remove()" [title]="auth.isAdmin() ? '' : 'Réservé au rôle admin (403)'">
          Supprimer
        </button>
      </div>
      @if (message()) {
        <p [class.error]="isError()">{{ message() }}</p>
      }

      <h2>Étapes</h2>
      <table class="data">
        <thead><tr><th>Ordre</th><th>Acte</th><th>Dent</th><th>Statut</th><th></th></tr></thead>
        <tbody>
          @for (etape of p.etapes; track etape.id) {
            <tr>
              <td>{{ etape.ordre }}</td>
              <td>{{ etape.acteCode }}</td>
              <td>{{ etape.dent ?? '-' }}</td>
              <td>{{ etape.statut }}</td>
              <td>
                @if (canRealise(p, etape)) {
                  <button mat-button (click)="realiser(etape)">Réaliser (publie « plan.etape.realisee »)</button>
                }
              </td>
            </tr>
          }
        </tbody>
      </table>

      <div class="columns">
        <section>
          <h2>Factures</h2>
          <table class="data">
            <thead><tr><th>#</th><th>Étape</th><th>Montant</th><th>Émise le</th></tr></thead>
            <tbody>
              @for (f of factures(); track f.id) {
                <tr><td>{{ f.id }}</td><td>{{ f.etapeId }}</td><td>{{ f.montant }}</td><td>{{ f.emiseLe | date: 'short' }}</td></tr>
              } @empty {
                <tr><td colspan="4" class="muted">Aucune facture.</td></tr>
              }
            </tbody>
          </table>
        </section>
        <section>
          <h2>Échéancier</h2>
          <table class="data">
            <thead><tr><th>Date limite</th><th>Montant</th><th>Réglée</th></tr></thead>
            <tbody>
              @for (e of echeances(); track e.id) {
                <tr><td>{{ e.dateLimite }}</td><td>{{ e.montant }}</td><td>{{ e.reglee ? 'oui' : 'non' }}</td></tr>
              } @empty {
                <tr><td colspan="3" class="muted">Aucune échéance.</td></tr>
              }
            </tbody>
          </table>
        </section>
      </div>
    } @else if (message()) {
      <p class="error">{{ message() }}</p>
    } @else {
      <p>Chargement…</p>
    }
  `,
  styles: `
    .actions { display: flex; flex-wrap: wrap; gap: 0.5rem; margin-bottom: 0.5rem; }
    .danger { color: var(--mat-sys-error); }
    .columns { display: grid; grid-template-columns: 1fr 1fr; gap: 1.5rem; }
  `,
})
export class PlanDetail {
  private readonly service = inject(PlanService);
  private readonly router = inject(Router);
  protected readonly auth = inject(AuthService);

  /** Paramètre de route :id */
  readonly id = input.required<string>();

  protected readonly plan = signal<Plan | null>(null);
  protected readonly factures = signal<Facture[]>([]);
  protected readonly echeances = signal<Echeance[]>([]);
  protected readonly message = signal('');
  protected readonly isError = signal(false);

  constructor() {
    effect(() => this.load(Number(this.id())));
  }

  protected canRealise(plan: Plan, etape: Etape): boolean {
    return (plan.statut === 'ACCEPTE' || plan.statut === 'EN_COURS') && etape.statut !== 'REALISEE';
  }

  protected transition(action: 'proposer' | 'accepter' | 'demarrer' | 'abandonner'): void {
    const plan = this.plan();
    if (!plan) return;
    this.service.transition(plan.id, action).subscribe({
      next: (updated) => {
        this.plan.set(updated);
        this.info(`Plan ${updated.statut}`);
        this.loadFinance(updated.id);
      },
      error: (err) => this.fail(err),
    });
  }

  protected realiser(etape: Etape): void {
    const plan = this.plan();
    if (!plan) return;
    this.service.realiserEtape(plan.id, etape.id).subscribe({
      next: (facture) => {
        this.info(`Étape ${etape.ordre} réalisée : facture ${facture.id} (${facture.montant} TND)`);
        this.load(plan.id);
      },
      error: (err) => this.fail(err),
    });
  }

  protected remove(): void {
    const plan = this.plan();
    if (!plan) return;
    this.service.delete(plan.id).subscribe({
      next: () => this.router.navigate(['/plans']),
      error: (err) => this.fail(err),
    });
  }

  private load(id: number): void {
    this.service.get(id).subscribe({
      next: (plan) => this.plan.set(plan),
      error: (err) => this.fail(err),
    });
    this.loadFinance(id);
  }

  private loadFinance(id: number): void {
    this.service.factures(id).subscribe({ next: (f) => this.factures.set(f), error: () => this.factures.set([]) });
    this.service.echeancier(id).subscribe({ next: (e) => this.echeances.set(e), error: () => this.echeances.set([]) });
  }

  private info(text: string): void {
    this.isError.set(false);
    this.message.set(text);
  }

  private fail(err: unknown): void {
    this.isError.set(true);
    this.message.set(describeHttpError(err));
  }
}
