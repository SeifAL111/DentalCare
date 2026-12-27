import { Component, DestroyRef, computed, effect, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DatePipe, DecimalPipe } from '@angular/common';
import { Title } from '@angular/platform-browser';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { take, timer } from 'rxjs';
import { describeHttpError } from '../../core/services/http-error';
import { BookingDialog } from '../../shared/ui/booking-dialog';
import { ConfirmData, ConfirmDialog } from '../../shared/ui/confirm-dialog';
import { StatusBadge } from '../../shared/ui/status-badge';
import { codeLabel, personName } from '../../shared/util/format';
import { Acte, ActeAPlanifier, Echeance, Etape, Facture, Plan, RendezVous, StatutPlan, Suivi } from './plan.models';
import { PlanService } from './plan.service';

type Action = 'proposer' | 'accepter' | 'demarrer' | 'abandonner';

/** Parcours normal d'un plan ; ABANDONNE en sort à tout moment. */
const PARCOURS: { statut: StatutPlan; label: string }[] = [
  { statut: 'BROUILLON', label: 'Brouillon' },
  { statut: 'PROPOSE', label: 'Proposé' },
  { statut: 'ACCEPTE', label: 'Accepté' },
  { statut: 'EN_COURS', label: 'En cours' },
  { statut: 'TERMINE', label: 'Terminé' },
];

@Component({
  selector: 'app-plan-detail',
  imports: [RouterLink, DatePipe, DecimalPipe, MatButtonModule, MatProgressBarModule, StatusBadge],
  template: `
    <a class="back" routerLink="/plans">← Tous les plans</a>

    @if (plan(); as p) {
      <header class="page-header">
        <div>
          <h1 class="page-title">Plan n° {{ p.id }} · {{ name(p.patientId) }}</h1>
          <p>
            <app-status [value]="p.statut" />
            <span class="devis">Devis : <strong>{{ p.devis ? (p.devis.montantTotal | number: '1.2-2') + ' TND' : '–' }}</strong></span>
          </p>
        </div>
        <div class="actions">
          @switch (p.statut) {
            @case ('BROUILLON') {
              <button mat-flat-button (click)="transition('proposer')" [disabled]="busy()">Proposer au patient</button>
            }
            @case ('PROPOSE') {
              <button mat-flat-button (click)="transition('accepter')" [disabled]="busy()">Accepter le plan</button>
            }
            @case ('ACCEPTE') {
              <button mat-flat-button (click)="transition('demarrer')" [disabled]="busy()">Démarrer les soins</button>
            }
          }
          @if (p.statut !== 'TERMINE' && p.statut !== 'ABANDONNE') {
            <button mat-stroked-button (click)="abandon()" [disabled]="busy()">Abandonner</button>
          }
          @if (p.statut === 'BROUILLON') {
            <button mat-stroked-button class="danger" (click)="remove()" [disabled]="busy()" title="Réservé au rôle admin">
              Supprimer
            </button>
          }
        </div>
      </header>

      @if (message()) {
        <p class="notice" [class.error]="isError()" [attr.role]="isError() ? 'alert' : 'status'">{{ message() }}</p>
      }

      @if (p.motifRefusLabo) {
        <p class="notice error" role="alert">
          Refus du laboratoire : {{ p.motifRefusLabo }}.
          {{ p.statut === 'PROPOSE' ? "L'acceptation du plan a été annulée, vous pourrez l'accepter de nouveau." : '' }}
        </p>
      }

      @if (p.statut === 'ABANDONNE') {
        <p class="notice">
          Plan abandonné : les échéances non réglées sont annulées. Les actes déjà réalisés restent facturés.
        </p>
        @for (rdv of rdvAAnnuler(); track rdv.id) {
          <p class="notice">
            Plan abandonné : pensez à annuler le rendez-vous du {{ rdv.debut | date: 'd MMMM yyyy à HH:mm' }}
            ({{ acteLabel(rdv.acteCode) }}).
          </p>
        }
      } @else {
        <ol class="parcours" aria-label="Avancement du plan">
          @for (step of parcours; track step.statut; let i = $index) {
            <li [class.done]="i < position()" [class.current]="i === position()"
                [attr.aria-current]="i === position() ? 'step' : null">{{ step.label }}</li>
          }
        </ol>
      }

      <h2 class="section-title">Étapes</h2>
      <div class="table-wrap">
        <table class="data">
          <thead>
            <tr><th scope="col">Ordre</th><th scope="col">Acte</th><th scope="col">Dent</th><th scope="col">Statut</th>@if (nextEtapeId()) {<th scope="col">Action</th>}</tr>
          </thead>
          <tbody>
            @for (etape of p.etapes; track etape.id) {
              <tr>
                <td data-label="Ordre">{{ etape.ordre }}</td>
                <td data-label="Acte">{{ acteLabel(etape.acteCode) }}</td>
                <td data-label="Dent">{{ etape.dent ?? '–' }}</td>
                <td data-label="Statut">
                  <app-status [value]="etape.statut" />
                  @if (bloquee(etape)) {
                    <span class="muted"> jusqu’au {{ etape.bloqueeJusquau | date: 'd MMMM yyyy' }}</span>
                  }
                </td>
                @if (nextEtapeId()) {
                  <td>
                    @if (bloquee(etape)) {
                      <button mat-stroked-button (click)="debloquer(etape)" [disabled]="busy()">Débloquer</button>
                    } @else if (etape.id === nextEtapeId()) {
                      <button mat-stroked-button (click)="realiser(etape)" [disabled]="busy()">Marquer réalisée</button>
                    }
                  </td>
                }
              </tr>
            }
          </tbody>
        </table>
      </div>

      <div class="columns">
        <section>
          <h2 class="section-title">Rendez-vous à prendre</h2>
          <p class="muted">Envoyés à l'agenda par RabbitMQ quand le plan est accepté.</p>
          <ul class="list">
            @for (acte of rdvAPrendre(); track acte.id) {
              <li class="booking">
                <span>{{ acteLabel(acte.acteCode) }} <span class="muted">· reçu le {{ acte.recuLe | date: 'd MMM, HH:mm' }}</span></span>
                <button mat-stroked-button type="button" (click)="book(acte)">Prendre rendez-vous</button>
              </li>
            } @empty {
              <li class="muted">{{ agendaDown() ? 'Agenda indisponible pour le moment.' : 'Aucun acte en attente de rendez-vous.' }}</li>
            }
          </ul>
        </section>
        <section>
          <h2 class="section-title">Suivis ouverts</h2>
          <p class="muted">Ouverts par RabbitMQ quand une étape est réalisée et qu'un protocole existe.</p>
          <ul class="list">
            @for (suivi of suivisDuPlan(); track suivi.id) {
              <li class="booking">
                <span>{{ acteLabel(suivi.acteCode) }}{{ suivi.renforce ? ' (renforcé)' : '' }} <app-status [value]="suivi.statut" /></span>
                @if (suivi.statut !== 'CLOTURE') {
                  <button mat-stroked-button type="button" (click)="cloturer(suivi)" [disabled]="busy()">Clôturer</button>
                }
              </li>
            } @empty {
              <li class="muted">{{ suiviDown() ? 'Suivi indisponible pour le moment.' : 'Aucun suivi ouvert pour ce plan.' }}</li>
            }
          </ul>
        </section>
        <section>
          <h2 class="section-title">Factures</h2>
          <ul class="list">
            @for (f of factures(); track f.id) {
              <li><span>Facture n° {{ f.id }} · {{ f.emiseLe | date: 'd MMM yyyy' }}</span><strong>{{ f.montant | number: '1.2-2' }} TND</strong></li>
            } @empty {
              <li class="muted">Aucune facture. Une facture est créée à chaque étape réalisée.</li>
            }
          </ul>
        </section>
        <section>
          <h2 class="section-title">Échéancier</h2>
          <ul class="list">
            @for (e of echeances(); track e.id) {
              <li><span>{{ e.dateLimite | date: 'd MMM yyyy' }} <app-status [value]="e.statut" /></span><strong>{{ e.montant | number: '1.2-2' }} TND</strong></li>
            } @empty {
              <li class="muted">Aucune échéance.</li>
            }
          </ul>
        </section>
      </div>
    } @else if (message()) {
      <p class="notice error" role="alert">{{ message() }}</p>
    } @else {
      <mat-progress-bar mode="indeterminate" aria-label="Chargement" />
    }
  `,
  styles: `
    .back { display: inline-block; margin-bottom: 0.75rem; color: var(--mat-sys-primary); }
    .devis { margin-left: 0.75rem; }
    .actions { display: flex; flex-wrap: wrap; gap: 0.5rem; }
    .danger:not(:disabled) { color: var(--mat-sys-error); }
    .parcours { display: flex; gap: 0.5rem; list-style: none; padding: 0; margin: 1.25rem 0; overflow-x: auto; }
    .parcours li {
      flex: 1; min-width: 0; padding-top: 0.5rem; border-top: 4px solid var(--mat-sys-outline-variant);
      color: var(--mat-sys-on-surface-variant);
    }
    .parcours .done { border-color: var(--mat-sys-primary); }
    .parcours .current { border-color: var(--mat-sys-primary); color: var(--mat-sys-primary); font-weight: 500; }
    @media (max-width: 700px) {
      .parcours { gap: 0.25rem; font: var(--mat-sys-label-small); }
    }
    .booking { flex-wrap: wrap; align-items: center; }
    .columns { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 420px), 1fr)); gap: 0 1.5rem; }
    .columns p { margin: -0.25rem 0 0.75rem; }
    .list { list-style: none; margin: 0; padding: 0; }
    .list li {
      display: flex; justify-content: space-between; gap: 1rem; padding: 0.65rem 0;
      border-top: 1px solid var(--mat-sys-outline-variant);
    }
  `,
})
export class PlanDetail {
  private readonly service = inject(PlanService);
  private readonly router = inject(Router);
  private readonly title = inject(Title);
  private readonly dialog = inject(MatDialog);
  private readonly destroyRef = inject(DestroyRef);

  /** Paramètre de route :id */
  readonly id = input.required<string>();

  protected readonly plan = signal<Plan | null>(null);
  protected readonly actes = signal<Acte[]>([]);
  protected readonly factures = signal<Facture[]>([]);
  protected readonly echeances = signal<Echeance[]>([]);
  protected readonly aPlanifier = signal<ActeAPlanifier[]>([]);
  protected readonly rendezVous = signal<RendezVous[]>([]);
  protected readonly suivis = signal<Suivi[]>([]);
  protected readonly agendaDown = signal(false);
  protected readonly suiviDown = signal(false);
  protected readonly message = signal('');
  protected readonly isError = signal(false);
  protected readonly busy = signal(false);

  protected readonly parcours = PARCOURS;
  protected readonly name = personName;
  protected readonly position = computed(() => PARCOURS.findIndex((s) => s.statut === this.plan()?.statut));

  /** plan-traitement impose l'ordre : seule la première étape non réalisée peut l'être. */
  protected readonly nextEtapeId = computed(() => {
    const plan = this.plan();
    if (!plan || (plan.statut !== 'ACCEPTE' && plan.statut !== 'EN_COURS')) {
      return null;
    }
    const todo = plan.etapes.filter((e) => e.statut !== 'REALISEE').sort((a, b) => a.ordre - b.ordre);
    return todo[0]?.id ?? null;
  });

  private readonly etapesAFaire = computed(() => this.plan()?.etapes.filter((e) => e.statut !== 'REALISEE') ?? []);

  /** L'agenda est prévenu par RabbitMQ, avec un léger retard : on ne propose déjà plus un acte fait ou abandonné. */
  protected readonly rdvAPrendre = computed(() => {
    if (this.plan()?.statut === 'ABANDONNE') return [];
    return this.aPlanifier().filter((acte) =>
      this.etapesAFaire().some((e) => (acte.etapeId ? e.id === acte.etapeId : e.acteCode === acte.acteCode)),
    );
  });

  /** Plan abandonné : l'agenda n'annule rien tout seul, c'est à la clinique de décider. */
  protected readonly rdvAAnnuler = computed(() => {
    const etapes = new Set(this.etapesAFaire().map((e) => e.id));
    return this.rendezVous().filter((r) => r.statut === 'CONFIRME' && r.etapePlanId !== null && etapes.has(r.etapePlanId));
  });

  protected readonly suivisDuPlan = computed(() => {
    const etapes = new Set(this.plan()?.etapes.map((e) => e.id));
    return this.suivis().filter((s) => s.etapePlanId !== null && etapes.has(s.etapePlanId));
  });

  constructor() {
    effect(() => {
      // Autre plan : on efface l'ancien pour ne pas l'afficher si le nouveau est introuvable
      this.plan.set(null);
      this.message.set('');
      this.title.setTitle(`Plan n° ${this.id()} · DentalCare`);
      this.load(Number(this.id()));
    });
    this.service.catalogue().subscribe({ next: (actes) => this.actes.set(actes), error: () => this.actes.set([]) });
  }

  protected acteLabel(code: string): string {
    return this.actes().find((acte) => acte.code === code)?.libelle ?? codeLabel(code);
  }

  protected bloquee(etape: Etape): boolean {
    return etape.statut === 'EN_ATTENTE_CICATRISATION';
  }

  protected transition(action: Action): void {
    const plan = this.plan();
    if (!plan || this.busy()) return;
    this.busy.set(true);
    this.service.transition(plan.id, action).subscribe({
      next: (updated) => {
        this.plan.set(updated);
        this.info(
          action === 'accepter'
            ? "Plan accepté. L'agenda est prévenu par RabbitMQ (événement plan.accepte)."
            : action === 'abandonner'
              ? "L'agenda est prévenu par RabbitMQ (événement plan.abandonne)."
              : 'Le plan est à jour.',
        );
        this.refreshAfterEvent(updated);
      },
      error: (err) => this.fail(err),
    });
  }

  protected realiser(etape: Etape): void {
    const plan = this.plan();
    if (!plan || this.busy()) return;
    this.busy.set(true);
    this.service.realiserEtape(plan.id, etape.id).subscribe({
      next: () => {
        this.info(`Étape ${etape.ordre} réalisée et facturée (événement RabbitMQ plan.etape.realisee).`);
        this.load(plan.id);
        this.refreshAfterEvent(plan);
      },
      error: (err) => this.fail(err),
    });
  }

  protected debloquer(etape: Etape): void {
    this.confirm(
      { title: 'Débloquer cette étape ?', text: 'À faire seulement si la dent est cicatrisée.', action: 'Débloquer' },
      () => {
        const plan = this.plan();
        if (!plan || this.busy()) return;
        this.busy.set(true);
        this.service.debloquerEtape(plan.id, etape.id).subscribe({
          next: () => {
            this.info(`Étape ${etape.ordre} débloquée.`);
            this.load(plan.id);
          },
          error: (err) => this.fail(err),
        });
      },
    );
  }

  protected cloturer(suivi: Suivi): void {
    this.confirm(
      {
        title: 'Clôturer ce suivi ?',
        text: "La cicatrisation est confirmée : l'étape suivante sur cette dent est débloquée. Un suivi clôturé ne peut pas être rouvert.",
        action: 'Clôturer',
      },
      () => {
        const plan = this.plan();
        if (!plan || this.busy()) return;
        this.busy.set(true);
        this.service.cloturerSuivi(suivi.id).subscribe({
          next: () => {
            this.info('Suivi clôturé (événement RabbitMQ suivi.cicatrisation.confirmee).');
            this.loadRelated(plan);
            this.refreshAfterEvent(plan);
          },
          error: (err) => this.fail(err),
        });
      },
    );
  }

  protected book(acte: ActeAPlanifier): void {
    BookingDialog.open(this.dialog, { patientId: acte.patientId, acteCode: acte.acteCode, etapePlanId: acte.etapeId }).subscribe((message) => {
      const plan = this.plan();
      if (message && plan) {
        this.info(message);
        this.loadRelated(plan);
      }
    });
  }

  protected abandon(): void {
    this.confirm(
      { title: 'Abandonner ce plan ?', text: 'Un plan abandonné ne peut pas être repris.', action: 'Abandonner le plan' },
      () => this.transition('abandonner'),
    );
  }

  protected remove(): void {
    const plan = this.plan();
    if (!plan) return;
    this.confirm(
      { title: `Supprimer le plan n° ${plan.id} ?`, text: 'Cette suppression est définitive.', action: 'Supprimer le plan' },
      () => {
        this.busy.set(true);
        this.service.delete(plan.id).subscribe({
          next: () => this.router.navigate(['/plans']),
          error: (err) => this.fail(err),
        });
      },
    );
  }

  private confirm(data: ConfirmData, then: () => void): void {
    this.dialog
      .open(ConfirmDialog, { data })
      .afterClosed()
      .subscribe((ok) => ok && then());
  }

  private load(id: number): void {
    this.service.get(id).subscribe({
      next: (plan) => {
        this.plan.set(plan);
        this.loadRelated(plan);
      },
      error: (err) => this.fail(err),
    });
  }

  private loadRelated(plan: Plan): void {
    this.service.factures(plan.id).subscribe({ next: (f) => this.factures.set(f), error: () => this.factures.set([]) });
    this.service.echeancier(plan.id).subscribe({ next: (e) => this.echeances.set(e), error: () => this.echeances.set([]) });
    this.service.actesAPlanifier(plan.id).subscribe({
      next: (actes) => {
        this.aPlanifier.set(actes);
        this.agendaDown.set(false);
      },
      error: () => {
        this.aPlanifier.set([]);
        this.agendaDown.set(true);
      },
    });
    this.rendezVous.set([]);
    if (plan.statut === 'ABANDONNE') {
      this.service.rendezVous(plan.patientId).subscribe({ next: (r) => this.rendezVous.set(r), error: () => this.rendezVous.set([]) });
    }
    this.service.suivis(plan.patientId).subscribe({
      next: (suivis) => {
        this.suivis.set(suivis);
        this.suiviDown.set(false);
      },
      error: () => {
        this.suivis.set([]);
        this.suiviDown.set(true);
      },
    });
  }

  /**
   * RabbitMQ est asynchrone : l'effet arrive juste après la réponse, on relit donc deux fois. Le plan aussi :
   * le laboratoire peut refuser la commande, et un suivi clôturé débloque une étape.
   */
  private refreshAfterEvent(plan: Plan): void {
    timer(800, 2200)
      .pipe(take(2), takeUntilDestroyed(this.destroyRef))
      .subscribe(() => {
        this.service.get(plan.id).subscribe({
          next: (recent) => {
            if (this.plan()?.id !== recent.id) return; // l'utilisateur a changé de plan
            if (recent.motifRefusLabo && !this.isError()) this.message.set('');
            this.plan.set(recent);
            this.loadRelated(recent);
          },
          error: () => this.loadRelated(plan),
        });
      });
  }

  private info(text: string): void {
    this.busy.set(false);
    this.isError.set(false);
    this.message.set(text);
  }

  private fail(err: unknown): void {
    this.busy.set(false);
    this.isError.set(true);
    this.message.set(describeHttpError(err));
  }
}
