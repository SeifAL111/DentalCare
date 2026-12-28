import { DatePipe } from '@angular/common';
import {
  Component,
  DestroyRef,
  TemplateRef,
  computed,
  inject,
  input,
  linkedSignal,
  signal,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { RouterLink } from '@angular/router';
import { CoordinationApi } from '../../core/services/coordination-api';
import { Notifications } from '../../core/services/notifications';
import { Patients } from '../../core/services/patients';
import { Session } from '../../core/services/session';
import { Icon } from '../../shared/components/icon';
import { IconName } from '../../shared/components/icons';
import { LoadState } from '../../shared/components/load-state';
import { PageHeading } from '../../shared/components/page-heading';
import { Panel } from '../../shared/components/panel';
import { StatusBadge } from '../../shared/components/status-badge';
import { Proposition } from '../../shared/models/coordination';
import { Notifier } from '../../shared/notifier';
import { LibellePipe } from '../../shared/pipes/libelle-pipe';
import { PersonnePipe } from '../../shared/pipes/personne-pipe';
import { valeurOu } from '../../shared/resource';
import { Agent, agentPour } from '../../shared/rules';
import { MessageDialog } from './message-dialog';
import { NoteDialog } from './note-dialog';

type Onglet = 'propositions' | 'messages' | 'conversations' | 'audit';

const AGENTS: {
  code: Agent;
  nom: string;
  role: string;
  icon: IconName;
  couleur: string;
  declencheur: string;
}[] = [
  {
    code: 'SECRETAIRE',
    nom: 'Secrétaire',
    role: 'Messages des patients et rendez-vous',
    icon: 'headset',
    couleur: '',
    declencheur:
      'Il lit le message d’un patient et propose un nouveau rendez-vous, un appel ou une réponse.',
  },
  {
    code: 'CLINIQUE',
    nom: 'Clinique',
    role: 'Plans de traitement et suivi',
    icon: 'file-text',
    couleur: 'purple',
    declencheur:
      'Il lit la note du dentiste et propose un plan. Le brouillon est créé après l’approbation.',
  },
  {
    code: 'LABORATOIRE',
    nom: 'Laboratoire',
    role: 'Prothèses en retard',
    icon: 'flask-conical',
    couleur: 'green',
    declencheur:
      'Il part tout seul quand une prothèse est en retard (événement RabbitMQ) et propose de reporter la pose.',
  },
];

@Component({
  selector: 'app-coordination-page',
  imports: [
    DatePipe,
    RouterLink,
    ReactiveFormsModule,
    MatDialogModule,
    Icon,
    LoadState,
    PageHeading,
    Panel,
    StatusBadge,
    LibellePipe,
    PersonnePipe,
  ],
  templateUrl: './coordination-page.html',
  styleUrl: './coordination-page.scss',
})
export class CoordinationPage {
  private readonly api = inject(CoordinationApi);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  private readonly notifications = inject(Notifications);
  private readonly fb = inject(FormBuilder).nonNullable;
  protected readonly session = inject(Session);
  protected readonly patients = inject(Patients);

  protected readonly onglets: { code: Onglet; libelle: string }[] = [
    { code: 'propositions', libelle: 'Propositions' },
    { code: 'messages', libelle: 'Messages aux patients' },
    { code: 'conversations', libelle: 'Conversations' },
    { code: 'audit', libelle: 'Journal des décisions' },
  ];
  protected readonly onglet = signal<Onglet>('propositions');
  protected readonly agents = AGENTS;
  /** `?agent=CLINIQUE` opens the page on that agent, as the plans page does after a note. */
  readonly agentDemande = input<string>(undefined, { alias: 'agent' });
  protected readonly agent = linkedSignal(
    () => AGENTS.find((agent) => agent.code === this.agentDemande()) ?? AGENTS[0],
  );

  protected readonly propositions = rxResource({ stream: () => this.api.propositions() });
  protected readonly visibles = computed(() =>
    valeurOu(this.propositions, []).filter(
      (proposition) => agentPour(proposition) === this.agent().code,
    ),
  );

  protected readonly messages = rxResource({
    params: () => (this.onglet() === 'messages' ? true : undefined),
    stream: () => this.api.messages(),
  });
  protected readonly conversations = rxResource({ stream: () => this.api.conversations() });
  /** Opens on the first conversation, then follows the user's choice. */
  protected readonly conversationId = linkedSignal(() => valeurOu(this.conversations, [])[0]?.id);
  protected readonly conversation = rxResource({
    params: () => this.conversationId(),
    stream: ({ params }) => this.api.conversation(params),
  });
  protected readonly audit = rxResource({
    params: () => (this.onglet() === 'audit' ? true : undefined),
    stream: () => this.api.audit(),
  });

  protected readonly messageForm = this.fb.group({ contenu: ['', Validators.required] });
  protected readonly conversationForm = this.fb.group({
    patientId: ['', Validators.required],
    sujet: ['', Validators.required],
    message: ['', Validators.required],
  });
  protected readonly decision = signal<{
    proposition: Proposition;
    action: 'approuver' | 'rejeter';
  } | null>(null);

  constructor() {
    // Proposals come from events and from the model, so they can appear at any moment.
    const horloge = setInterval(() => this.propositions.reload(), 5_000);
    inject(DestroyRef).onDestroy(() => clearInterval(horloge));
  }

  protected enAttentePour(agent: Agent): number {
    return valeurOu(this.propositions, []).filter(
      (proposition) => proposition.statut === 'EN_ATTENTE' && agentPour(proposition) === agent,
    ).length;
  }

  /** A plan is a clinical decision: the service refuses it to an assistant (403). */
  protected peutApprouver(proposition: Proposition): boolean {
    return proposition.serviceCible !== 'PLAN' || this.session.peutSoigner();
  }

  /** Agent Secrétaire: the service answers at once, the proposal arrives a few seconds later. */
  protected messagePatient() {
    this.dialog
      .open<MessageDialog, void, string>(MessageDialog, { width: '520px', maxWidth: '95vw' })
      .afterClosed()
      .subscribe((message) => {
        if (message) {
          this.notifier.informer('Message transmis à l’agent. Sa proposition arrive ici.');
          this.propositions.reload();
        }
      });
  }

  /** Agent Clinique: the proposal is ready when the window closes. */
  protected noteDentiste() {
    this.dialog
      .open<NoteDialog, void, boolean>(NoteDialog, { width: '520px', maxWidth: '95vw' })
      .afterClosed()
      .subscribe((ok) => {
        if (ok) {
          this.notifier.informer('Plan proposé par l’agent. Vérifiez chaque ligne.');
          this.propositions.reload();
        }
      });
  }

  protected demanderDecision(
    template: TemplateRef<unknown>,
    proposition: Proposition,
    action: 'approuver' | 'rejeter',
  ) {
    this.decision.set({ proposition, action });
    this.dialog.open(template, { width: '460px', maxWidth: '95vw' });
  }

  protected decider({ proposition, action }: NonNullable<ReturnType<typeof this.decision>>) {
    this.notifier.executer(
      this.api.decider(proposition.id, action),
      ({ resultat }) =>
        action === 'approuver' ? (resultat ?? 'Proposition approuvée.') : 'Proposition rejetée.',
      () => {
        this.dialog.closeAll();
        this.propositions.reload();
        this.notifications.source.reload();
      },
    );
  }

  protected ouvrirConversation(template: TemplateRef<unknown>) {
    this.conversationForm.reset();
    this.dialog.open(template, { width: '480px', maxWidth: '95vw' });
  }

  protected creerConversation() {
    this.notifier.executer(
      this.api.ouvrirConversation(this.conversationForm.getRawValue()),
      'Conversation ouverte.',
      () => {
        this.dialog.closeAll();
        this.conversations.reload();
      },
    );
  }

  protected envoyer(id: number) {
    this.notifier.executer(
      this.api.envoyerMessage(id, this.session.profil().id, this.messageForm.getRawValue().contenu),
      'Message envoyé.',
      () => {
        this.messageForm.reset();
        this.conversation.reload();
      },
    );
  }
}
