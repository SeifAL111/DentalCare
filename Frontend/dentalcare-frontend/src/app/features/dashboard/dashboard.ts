import { Component, Signal, computed, inject, linkedSignal, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { Title } from '@angular/platform-browser';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { API_GATEWAY_URL } from '../../core/services/api-config';
import { ApiClient } from '../../core/services/api-client';
import { StatusBadge } from '../../shared/ui/status-badge';
import { codeLabel, personName } from '../../shared/util/format';
import { BouchePatient } from '../odontogram/bouche-patient';
import { Plan, RendezVous } from '../treatment-plans/plan.models';

/** undefined = en cours, null = service indisponible */
type Lecture<T> = Signal<T[] | null | undefined>;

const PLAN_OUVERT = ['BROUILLON', 'PROPOSE', 'ACCEPTE', 'EN_COURS'];

@Component({
  selector: 'app-dashboard',
  imports: [DatePipe, MatButtonModule, RouterLink, StatusBadge, BouchePatient],
  template: `
    <header class="page-header">
      <div>
        <h1 class="page-title">Bonjour {{ prenom }}</h1>
        <p class="muted">À traiter à la clinique, ce {{ aujourdhui | date: 'EEEE d MMMM' }}.</p>
      </div>
      <a mat-flat-button routerLink="/plans" [queryParams]="{ nouveau: 1 }">Nouveau plan</a>
    </header>

    <ul class="attention">
      @for (item of attention; track item.label) {
        <li>
          <a [routerLink]="item.lien" [class.calme]="item.nombre() === 0">
            <strong>{{ item.nombre() ?? '–' }}</strong>
            <span>{{ item.label }}</span>
            @if (item.nombre() === null) {
              <small class="error">Service indisponible</small>
            }
          </a>
        </li>
      }
    </ul>

    <h2 class="section-title">Patients en traitement</h2>
    @if (plans() === null) {
      <p class="notice error" role="alert">Les plans de traitement sont indisponibles. Réessayez dans quelques secondes.</p>
    } @else if (plans() === undefined) {
      <div class="attente" role="status" aria-label="Chargement"></div>
    } @else if (patients().length === 0) {
      <p class="notice vide">Aucun plan ouvert. <a routerLink="/plans" [queryParams]="{ nouveau: 1 }">Créer un plan</a></p>
    } @else {
      <div class="traitement">
        <ul class="patients" aria-label="Patients">
          @for (p of patients(); track p.id) {
            <li>
              <button type="button" [attr.aria-pressed]="p.id === patient()" (click)="choisir(p.id)">
                <strong>{{ name(p.id) }}</strong>
                <span class="muted">{{ p.prochaine }}</span>
              </button>
            </li>
          }
        </ul>
        <div class="film">
          <app-bouche-patient [patientId]="patient()" [etapes]="etapes()" [(choisie)]="dent" />
          <ul class="plans" [attr.aria-label]="'Plans de ' + name(patient() ?? '')">
            @for (plan of plansDuPatient(); track plan.id) {
              <li><a [routerLink]="['/plans', plan.id]">Plan n° {{ plan.id }}</a> <app-status [value]="plan.statut" /></li>
            }
          </ul>
        </div>
      </div>
    }

    <h2 class="section-title agenda">Prochains rendez-vous</h2>
    @if (rdv() === null) {
      <p class="notice error" role="status">L'agenda est indisponible. Réessayez dans quelques secondes.</p>
    } @else {
      <ol class="rdv">
        @for (r of prochains(); track r.id) {
          <li>
            <span class="jour">{{ r.debut | date: 'EEE d MMM' }}</span>
            <strong>{{ r.debut | date: 'HH:mm' }}</strong>
            <span>{{ name(r.patientId) }}</span>
            <span class="muted">{{ acte(r.acteCode) }}</span>
          </li>
        } @empty {
          <li class="muted">{{ rdv() ? 'Aucun rendez-vous à venir.' : 'Chargement…' }}</li>
        }
      </ol>
    }
    <p class="source">Toutes les données passent par l'API Gateway ({{ gateway }}), avec votre token Keycloak.</p>
  `,
  styleUrl: './dashboard.scss',
})
export class Dashboard {
  private readonly api = inject(ApiClient);
  protected readonly gateway = inject(API_GATEWAY_URL);
  protected readonly prenom = personName(`patient-${inject(AuthService).username()}`);
  protected readonly aujourdhui = new Date();
  protected readonly name = personName;
  protected readonly acte = codeLabel;

  // Un appel par service : si l'un est arrêté, le reste de la page s'affiche quand même
  protected readonly plans = this.lire<Plan>('/api/plans');
  protected readonly rdv = this.lire<RendezVous & { patientId: string }>('/api/rdv');
  private readonly propositions = this.lire<{ statut: string }>('/api/propositions');

  protected readonly attention = [
    { label: 'Actes à planifier', lien: '/services/a-planifier', nombre: this.compter(this.lire('/api/rdv/a-planifier')) },
    {
      label: 'Propositions en attente', lien: '/services/propositions',
      nombre: this.compter(computed(() => this.propositions()?.filter((p) => p.statut === 'EN_ATTENTE') ?? (this.propositions() as null | undefined))),
    },
    { label: 'Commandes en retard', lien: '/services/protheses-en-retard', nombre: this.compter(this.lire('/api/protheses/en-retard')) },
    { label: 'Suivis en alerte', lien: '/services/suivis-en-alerte', nombre: this.compter(this.lire('/api/suivis/alertes')) },
  ];

  private readonly ouverts = computed(() => (this.plans() ?? []).filter((plan) => PLAN_OUVERT.includes(plan.statut)));

  /** Patients qui ont un plan ouvert, avec le prochain acte à faire. */
  protected readonly patients = computed(() =>
    [...new Set(this.ouverts().map((plan) => plan.patientId))].sort().map((id) => {
      const suivante = this.ouverts()
        .filter((plan) => plan.patientId === id)
        .flatMap((plan) => [...plan.etapes].sort((a, b) => a.ordre - b.ordre))
        .find((etape) => etape.statut !== 'REALISEE' && etape.statut !== 'ANNULEE');
      return {
        id,
        prochaine: suivante ? `${codeLabel(suivante.acteCode)}${suivante.dent ? `, dent ${suivante.dent}` : ''}` : 'Toutes les étapes sont faites',
      };
    }),
  );
  /** Le premier patient est choisi à l'ouverture. */
  protected readonly patient = linkedSignal<string | null>(() => this.patients()[0]?.id ?? null);
  protected readonly dent = signal<number | null>(null);
  protected readonly plansDuPatient = computed(() => 
    this.ouverts().filter((plan) => plan.patientId === this.patient()).sort((a, b) => b.id - a.id),
  );
  protected readonly etapes = computed(() => this.plansDuPatient().flatMap((plan) => plan.etapes));

  protected readonly prochains = computed(() =>
    (this.rdv() ?? [])
      .filter((r) => r.statut === 'CONFIRME' && new Date(r.debut) >= this.aujourdhui)
      .sort((a, b) => a.debut.localeCompare(b.debut))
      .slice(0, 5),
  );

  constructor() {
    inject(Title).setTitle('Accueil · DentalCare');
  }

  protected choisir(patientId: string): void {
    this.patient.set(patientId);
    this.dent.set(null);
  }

  private lire<T = unknown>(path: string): Lecture<T> {
    const valeur = signal<T[] | null | undefined>(undefined);
    this.api.get<T[]>(path).subscribe({ next: (lignes) => valeur.set(lignes), error: () => valeur.set(null) });
    return valeur;
  }

  private compter(lignes: Lecture<unknown>): Signal<number | null | undefined> {
    return computed(() => lignes()?.length ?? (lignes() as null | undefined));
  }
}
