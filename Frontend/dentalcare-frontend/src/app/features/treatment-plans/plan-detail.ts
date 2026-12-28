import { Component, DestroyRef, computed, effect, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DatePipe } from '@angular/common';
import { Title } from '@angular/platform-browser';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { take, timer } from 'rxjs';
import { describeHttpError } from '../../core/services/http-error';
import { Session } from '../../core/services/session';
import { BookingDialog } from '../../shared/ui/booking-dialog';
import { ConfirmData, ConfirmDialog } from '../../shared/ui/confirm-dialog';
import { AccordDevis } from '../../shared/components/accord-devis';
import { MontantPipe } from '../../shared/pipes/montant-pipe';
import { StatusBadge } from '../../shared/ui/status-badge';
import { codeLabel, personName } from '../../shared/util/format';
import { BouchePatient } from '../odontogram/bouche-patient';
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
  imports: [RouterLink, DatePipe, MontantPipe, MatButtonModule, StatusBadge, BouchePatient, AccordDevis],
  template: `
    <a class="back" routerLink="/plans">Tous les plans</a>

    @if (plan(); as p) {
      <header class="page-header">
        <div>
          <h1 class="page-title">{{ name(p.patientId) }}</h1>
          <p class="resume">Plan n° {{ p.id }}<app-status [value]="p.statut" /></p>
          <p class="muted"><app-accord-devis [devis]="p.devis" /></p>
        </div>
        <p class="devis">
          <span class="muted">Devis</span>
          <strong>{{ p.devis?.montantTotal | montant }}</strong>
        </p>
        <div class="actions">
          @switch (p.statut) {
            @case ('BROUILLON') {
              <button mat-flat-button (click)="transition('proposer')" [disabled]="busy()">Proposer au patient</button>
            }
            @case ('PROPOSE') {
              <button mat-stroked-button (click)="enregistrerAccord()" [disabled]="busy()">Accord donné à la clinique</button>
            }
            @case ('ACCEPTE') {
              <button mat-flat-button (click)="transition('demarrer')" [disabled]="busy()">Démarrer les soins</button>
              @if (rdvAPrendre().length) {
                <button mat-stroked-button (click)="reserverSeances()" [disabled]="busy()">Réserver toutes les séances</button>
              }
            }
          }
          @if (p.statut !== 'TERMINE' && p.statut !== 'ABANDONNE') {
            <button mat-stroked-button (click)="abandon()" [disabled]="busy()">Abandonner</button>
          }
          @if (p.statut === 'BROUILLON' && session.peutSupprimer()) {
            <button mat-stroked-button class="danger" (click)="remove()" [disabled]="busy()">
              Supprimer
            </button>
          }
        </div>
      </header>

      @if (message()) {
        <p class="notice" [class.error]="isError()" [attr.role]="isError() ? 'alert' : 'status'">{{ message() }}</p>
      }

      @if (p.statut === 'PROPOSE') {
        <p class="notice" role="status">
          En attente de la réponse du patient. Il accepte le devis avec son compte, dans « Plans & devis ».
        </p>
      }

      @if (p.motifRefusLabo) {
        <p class="notice error" role="alert">
          Refus du laboratoire : {{ p.motifRefusLabo }}.
          {{ p.statut === 'PROPOSE' ? "L'acceptation du plan a été annulée, le patient devra donner son accord de nouveau." : '' }}
        </p>
      }

      @if (p.motifRefusAgenda) {
        <p class="notice error" role="alert">
          Séances non réservées : {{ p.motifRefusAgenda }}.
          {{ p.statut === 'PROPOSE' ? "L'acceptation du plan a été annulée, aucune séance n'est gardée." : '' }}
          {{ p.statut === 'ACCEPTE' ? 'Le plan reste accepté : prenez les rendez-vous un par un.' : '' }}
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

      <app-bouche-patient [patientId]="p.patientId" [etapes]="p.etapes" [acte]="libelle()" [allumage]="true" [(choisie)]="dent" />

      <div class="columns">
        <section>
          <h2 class="section-title">Étapes</h2>
          @for (groupe of groupes(); track groupe.dent) {
            <div class="groupe" [class.choisi]="groupe.dent !== null && groupe.dent === dent()">
              @if (groupe.dent) {
                <button type="button" class="dent" [attr.aria-pressed]="groupe.dent === dent()" (click)="dent.set(groupe.dent)">
                  Dent {{ groupe.dent }}
                </button>
              } @else {
                <span class="dent">Toute la bouche</span>
              }
              <ol>
                @for (etape of groupe.etapes; track etape.id) {
                  <li>
                    <span class="ordre">{{ etape.ordre }}</span>
                    <span class="acte">
                      <strong>{{ acteLabel(etape.acteCode) }}</strong>
                      <app-status [value]="etape.statut" />
                      @if (bloquee(etape)) {
                        <span class="muted">Bloquée : la dent cicatrise jusqu’au {{ etape.bloqueeJusquau | date: 'd MMMM yyyy' }}, ou jusqu'à la clôture du suivi.</span>
                      }
                    </span>
                    @if (nextEtapeId() && bloquee(etape) && session.peutSoigner()) {
                      <button mat-stroked-button (click)="debloquer(etape)" [disabled]="busy()">Débloquer</button>
                    } @else if (etape.id === nextEtapeId() && session.peutSoigner()) {
                      <button [matButton]="p.statut === 'EN_COURS' ? 'filled' : 'outlined'" (click)="realiser(etape)" [disabled]="busy()">Marquer réalisée</button>
                    }
                  </li>
                }
              </ol>
            </div>
          }
        </section>

        <div>
          <section>
            <h2 class="section-title">Rendez-vous à prendre</h2>
            <ul class="list">
              @for (acte of rdvAPrendre(); track acte.id) {
                <li>
                  <span>{{ acteLabel(acte.acteCode) }}<br /><span class="muted">Reçu le {{ acte.recuLe | date: 'd MMM à HH:mm' }}</span></span>
                  <button mat-stroked-button type="button" (click)="book(acte)">Prendre rendez-vous</button>
                </li>
              } @empty {
                <li class="muted">{{ agendaDown() ? 'Agenda indisponible pour le moment.' : 'Aucun acte en attente. Ils arrivent par RabbitMQ quand le plan est accepté.' }}</li>
              }
            </ul>
          </section>
          <section>
            <h2 class="section-title">Suivis ouverts</h2>
            <ul class="list">
              @for (suivi of suivisDuPlan(); track suivi.id) {
                <li>
                  <span>{{ acteLabel(suivi.acteCode) }}{{ suivi.renforce ? ' (renforcé)' : '' }}<br /><app-status [value]="suivi.statut" /></span>
                  @if (suivi.statut !== 'CLOTURE' && session.peutSoigner()) {
                    <button mat-stroked-button type="button" (click)="cloturer(suivi)" [disabled]="busy()">Clôturer</button>
                  }
                </li>
              } @empty {
                <li class="muted">{{ suiviDown() ? 'Suivi indisponible pour le moment.' : 'Aucun suivi ouvert pour ce plan.' }}</li>
              }
            </ul>
          </section>
          <section>
            <h2 class="section-title">Échéancier</h2>
            <ul class="list">
              @for (e of echeances(); track e.id) {
                <li><span>{{ e.dateLimite | date: 'd MMMM yyyy' }}<br /><app-status [value]="e.statut" /></span><strong>{{ e.montant | montant }}</strong></li>
              } @empty {
                <li class="muted">Aucune échéance. Elles sont créées quand le plan est accepté.</li>
              }
            </ul>
          </section>
          <section>
            <h2 class="section-title">Factures</h2>
            <ul class="list">
              @for (f of factures(); track f.id) {
                <li><span>Facture n° {{ f.id }}<br /><span class="muted">{{ f.emiseLe | date: 'd MMMM yyyy' }}</span></span><strong>{{ f.montant | montant }}</strong></li>
              } @empty {
                <li class="muted">Aucune facture. Une facture est créée à chaque étape réalisée.</li>
              }
            </ul>
          </section>
        </div>
      </div>
    } @else if (message()) {
      <p class="notice error" role="alert">{{ message() }}</p>
    } @else {
      <div class="attente" role="status" aria-label="Chargement"></div>
    }
  `,
  styleUrl: './plan-detail.scss',
})
export class PlanDetail {
  private readonly service = inject(PlanService);
  private readonly router = inject(Router);
  private readonly title = inject(Title);
  private readonly dialog = inject(MatDialog);
  private readonly destroyRef = inject(DestroyRef);
  /** Les boutons suivent le rôle ; les services vérifient quand même. */
  protected readonly session = inject(Session);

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

  /** Dent choisie sur l'arcade ou dans la liste des étapes. */
  protected readonly dent = signal<number | null>(null);
  /** Les étapes, dent par dent, dans l'ordre du plan. */
  protected readonly groupes = computed(() => {
    const etapes = [...(this.plan()?.etapes ?? [])].sort((a, b) => a.ordre - b.ordre);
    return [...new Set(etapes.map((e) => e.dent ?? null))].map((dent) => ({
      dent,
      etapes: etapes.filter((e) => (e.dent ?? null) === dent),
    }));
  });
  /** Donné à l'arcade : change quand le catalogue est chargé. */
  protected readonly libelle = computed(() => {
    const actes = this.actes();
    return (code: string) => actes.find((acte) => acte.code === code)?.libelle ?? codeLabel(code);
  });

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
      this.dent.set(null);
      this.message.set('');
      this.title.setTitle(`Plan n° ${this.id()} · DentalCare`);
      this.load(Number(this.id()));
    });
    this.service.catalogue().subscribe({ next: (actes) => this.actes.set(actes), error: () => this.actes.set([]) });
  }

  protected acteLabel(code: string): string {
    return this.libelle()(code);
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
            ? "Accord enregistré. L'agenda et le laboratoire sont prévenus par RabbitMQ (événement plan.accepte)."
            : action === 'abandonner'
              ? "L'agenda est prévenu par RabbitMQ (événement plan.abandonne)."
              : 'Le plan est à jour.',
        );
        this.refreshAfterEvent(updated);
      },
      error: (err) => this.fail(err),
    });
  }

  /** Le patient a dit oui sans son compte : le service garde le nom de la personne connectée. */
  protected enregistrerAccord(): void {
    this.confirm(
      {
        title: 'Accord donné à la clinique ?',
        text: 'Le patient a accepté ce devis devant vous ou par téléphone. Votre nom est enregistré avec son accord.',
        action: "Enregistrer l'accord",
      },
      () => this.transition('accepter'),
    );
  }

  protected reserverSeances(): void {
    const plan = this.plan();
    if (!plan || this.busy()) return;
    this.busy.set(true);
    this.service.reserverSeances(plan.id).subscribe({
      next: (updated) => {
        this.plan.set(updated);
        this.info("L'agenda réserve les séances : voir la page « Agenda clinique ».");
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
            if ((recent.motifRefusLabo || recent.motifRefusAgenda) && !this.isError()) this.message.set('');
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
