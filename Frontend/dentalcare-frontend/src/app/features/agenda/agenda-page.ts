import { DatePipe } from '@angular/common';
import {
  Component,
  DestroyRef,
  TemplateRef,
  computed,
  effect,
  inject,
  input,
  signal,
  untracked,
  viewChild,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { Router } from '@angular/router';
import { Observable } from 'rxjs';
import { AgendaApi } from '../../core/services/agenda-api';
import { Patients } from '../../core/services/patients';
import { Session } from '../../core/services/session';
import { Avatar } from '../../shared/components/avatar';
import { Icon } from '../../shared/components/icon';
import { LoadState } from '../../shared/components/load-state';
import { PageHeading } from '../../shared/components/page-heading';
import { Panel } from '../../shared/components/panel';
import { StatusBadge } from '../../shared/components/status-badge';
import {
  ActeAPlanifier,
  Creneau,
  Disponibilite,
  Fauteuil,
  RendezVous,
} from '../../shared/models/agenda';
import { Notifier } from '../../shared/notifier';
import { LibellePipe } from '../../shared/pipes/libelle-pipe';
import { PersonnePipe } from '../../shared/pipes/personne-pipe';
import { valeurOu } from '../../shared/resource';
import { ajouterJours, dateIso, lundiDe, secondesRestantes } from '../../shared/rules';
import { BookingDialog } from '../../shared/ui/booking-dialog';

type Vue = 'jour' | 'semaine' | 'mois';

/** Acts known by the agenda, whose durations it keeps in its own cache. */
const ACTES = ['CONSULTATION', 'DETARTRAGE', 'DEVIT', 'EMPREINTE', 'POSE_COURONNE', 'EXTRACTION'];

@Component({
  selector: 'app-agenda-page',
  imports: [
    DatePipe,
    MatDialogModule,
    Avatar,
    Icon,
    LoadState,
    PageHeading,
    Panel,
    StatusBadge,
    LibellePipe,
    PersonnePipe,
  ],
  templateUrl: './agenda-page.html',
  styleUrl: './agenda-page.scss',
})
export class AgendaPage {
  private readonly api = inject(AgendaApi);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  private readonly router = inject(Router);
  protected readonly session = inject(Session);
  protected readonly patients = inject(Patients);

  /** `?nouveau=1` opens the booking form, as the dashboard button does. */
  readonly nouveau = input<string>();

  protected readonly vues: { code: Vue; libelle: string }[] = [
    { code: 'jour', libelle: 'Jour' },
    { code: 'semaine', libelle: 'Semaine' },
    { code: 'mois', libelle: 'Mois' },
  ];
  protected readonly heures = Array.from({ length: 11 }, (_, index) => index + 8);
  protected readonly actes = ACTES;
  protected readonly aujourdhui = dateIso(new Date());

  protected readonly vue = signal<Vue>('semaine');
  protected readonly date = signal(new Date());
  protected readonly praticien = signal('');
  protected readonly fauteuil = signal('');

  protected readonly rdv = rxResource({
    params: () => ({ patientId: this.session.patientId() }),
    stream: ({ params }) => this.api.rendezVous({ patientId: params.patientId }),
  });
  /** The services answer 403 to a patient for everything but their own bookings. */
  private readonly equipe = () => this.session.estEquipe() || undefined;
  protected readonly fauteuils = rxResource({
    params: this.equipe,
    stream: () => this.api.fauteuils(),
  });
  protected readonly disponibilites = rxResource({
    params: this.equipe,
    stream: () => this.api.disponibilites(),
  });
  protected readonly attente = rxResource({
    params: this.equipe,
    stream: () => this.api.listeAttente(),
  });
  protected readonly offres = rxResource({ params: this.equipe, stream: () => this.api.offres() });
  protected readonly aPlanifier = rxResource({
    params: this.equipe,
    stream: () => this.api.aPlanifier(),
  });

  protected readonly praticiens = computed(() => [
    ...new Set(valeurOu(this.disponibilites, []).map((plage) => plage.praticienId)),
  ]);

  /** Bookings by day. Cancelled and moved ones no longer occupy a slot. */
  private readonly rdvParJour = computed(() => {
    const jours = new Map<string, RendezVous[]>();
    const visibles = valeurOu(this.rdv, [])
      .filter((rdv) => rdv.statut !== 'ANNULE' && rdv.statut !== 'DEPLACE')
      .filter((rdv) => !this.praticien() || rdv.praticienId === this.praticien())
      .filter((rdv) => !this.fauteuil() || String(rdv.fauteuilId) === this.fauteuil())
      .sort((a, b) => a.debut.localeCompare(b.debut));
    for (const rdv of visibles) {
      const jour = rdv.debut.slice(0, 10);
      jours.set(jour, [...(jours.get(jour) ?? []), rdv]);
    }
    return jours;
  });

  protected readonly rdvDuJour = computed(() => this.rdvLe(this.date()));
  /** Monday to Saturday: some practitioners work on Saturday. */
  protected readonly semaine = computed(() => {
    const lundi = lundiDe(this.date());
    return Array.from({ length: 6 }, (_, index) => ajouterJours(lundi, index));
  });
  protected readonly mois = computed(() => {
    const date = this.date();
    const debut = lundiDe(new Date(date.getFullYear(), date.getMonth(), 1));
    return Array.from({ length: 42 }, (_, index) => ajouterJours(debut, index));
  });

  protected readonly enAttente = computed(() =>
    valeurOu(this.attente, []).filter((inscription) => inscription.statut === 'EN_ATTENTE'),
  );

  private readonly maintenant = signal(Date.now());
  protected readonly offresOuvertes = computed(() =>
    valeurOu(this.offres, [])
      .map((offre) => ({
        ...offre,
        secondes: secondesRestantes(offre.expireLe, this.maintenant()),
      }))
      .filter((offre) => offre.secondes > 0),
  );

  // Booking form: choosing an act and a day loads the free slots from the service.
  protected readonly patientChoisi = signal('');
  protected readonly acteChoisi = signal(ACTES[0]);
  protected readonly jourChoisi = signal(this.aujourdhui);
  protected readonly praticienChoisi = signal('');
  protected readonly creneauChoisi = signal<Creneau | null>(null);
  protected readonly urgence = signal(false);
  protected readonly motif = signal('');
  private readonly formulaireOuvert = signal(false);
  protected readonly creneaux = rxResource({
    params: () =>
      this.formulaireOuvert() && !this.urgence() && this.jourChoisi()
        ? { acte: this.acteChoisi(), jour: this.jourChoisi(), praticien: this.praticienChoisi() }
        : undefined,
    stream: ({ params }) => this.api.creneaux(params.acte, params.jour, params.praticien),
  });
  protected readonly creneauxParPraticien = computed(() => {
    const groupes = new Map<string, Creneau[]>();
    for (const creneau of valeurOu(this.creneaux, [])) {
      groupes.set(creneau.praticienId, [...(groupes.get(creneau.praticienId) ?? []), creneau]);
    }
    return [...groupes].map(([praticienId, creneaux]) => ({ praticienId, creneaux }));
  });
  protected readonly peutReserver = computed(
    () => !!this.patientChoisi() && (this.urgence() || !!this.creneauChoisi()),
  );

  private readonly reservation = viewChild.required<TemplateRef<unknown>>('reservation');

  constructor() {
    const horloge = setInterval(() => this.maintenant.set(Date.now()), 1000);
    inject(DestroyRef).onDestroy(() => clearInterval(horloge));

    effect(() => {
      if (this.nouveau() && this.session.estEquipe()) {
        untracked(() => this.ouvrirReservation());
      }
    });
    // A slot found for one act, day or practitioner is not valid for another.
    effect(() => {
      this.acteChoisi();
      this.jourChoisi();
      this.praticienChoisi();
      untracked(() => this.creneauChoisi.set(null));
    });
  }

  protected rdvLe(date: Date, heure?: number): RendezVous[] {
    const jour = this.rdvParJour().get(dateIso(date)) ?? [];
    return heure === undefined
      ? jour
      : jour.filter((rdv) => new Date(rdv.debut).getHours() === heure);
  }

  protected estAujourdhui(date: Date): boolean {
    return dateIso(date) === this.aujourdhui;
  }

  protected allerAujourdhui() {
    this.date.set(new Date());
  }

  protected deplacerVue(sens: 1 | -1) {
    const date = this.date();
    this.date.set(
      this.vue() === 'mois'
        ? new Date(date.getFullYear(), date.getMonth() + sens, 1)
        : ajouterJours(date, sens * (this.vue() === 'semaine' ? 7 : 1)),
    );
  }

  protected ouvrirJour(date: Date) {
    this.date.set(date);
    this.vue.set('jour');
  }

  protected plagesDe(praticienId: string): Disponibilite[] {
    const jours = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'];
    return valeurOu(this.disponibilites, [])
      .filter((plage) => plage.praticienId === praticienId)
      .filter((plage) => plage.jour === jours[this.date().getDay()])
      .sort((a, b) => a.debut.localeCompare(b.debut));
  }

  protected ouvrirReservation() {
    this.patientChoisi.set('');
    this.urgence.set(false);
    this.motif.set('');
    this.creneauChoisi.set(null);
    this.jourChoisi.set(
      dateIso(this.date()) < this.aujourdhui ? this.aujourdhui : dateIso(this.date()),
    );
    this.formulaireOuvert.set(true);
    this.creneaux.reload();
    this.dialog
      .open(this.reservation(), { width: '620px', maxWidth: '95vw' })
      .afterClosed()
      .subscribe(() => {
        this.formulaireOuvert.set(false);
        if (this.nouveau()) {
          void this.router.navigate(['/agenda']);
        }
      });
  }

  /** Books a step of an accepted plan: the slot stays linked to that step. */
  protected planifier({ patientId, acteCode, etapeId }: ActeAPlanifier) {
    BookingDialog.open(this.dialog, { patientId, acteCode, etapePlanId: etapeId }).subscribe(
      (message) => {
        if (message) {
          this.notifier.informer(message);
          this.recharger();
        }
      },
    );
  }

  protected reserver() {
    const creneau = this.creneauChoisi();
    const motif = this.motif().trim() || null;
    if (this.urgence()) {
      this.envoyer(this.api.reserverUrgence(this.patientChoisi(), motif), 'Urgence planifiée.');
    } else if (creneau) {
      this.envoyer(this.api.reserver(this.patientChoisi(), creneau, motif), 'Rendez-vous réservé.');
    }
  }

  protected inscrireEnAttente() {
    this.notifier.executer(
      this.api.inscrire(this.patientChoisi(), this.acteChoisi()),
      'Patient inscrit en liste d’attente.',
      () => {
        this.dialog.closeAll();
        this.attente.reload();
      },
    );
  }

  protected desinscrire(id: number) {
    this.notifier.executer(this.api.desinscrire(id), 'Inscription retirée.', () =>
      this.attente.reload(),
    );
  }

  protected readonly rdvChoisi = signal<RendezVous | null>(null);

  protected ouvrirRdv(template: TemplateRef<unknown>, rdv: RendezVous) {
    this.rdvChoisi.set(rdv);
    this.dialog.open(template, { width: '460px', maxWidth: '95vw' });
  }

  protected changerStatut(rdv: RendezVous, action: 'annuler' | 'terminer' | 'absent') {
    const succes = {
      annuler: 'Rendez-vous annulé. Le créneau est proposé à la liste d’attente.',
      terminer: 'Rendez-vous terminé.',
      absent: 'Absence enregistrée.',
    };
    this.envoyer(this.api.changerStatut(rdv.id, action), succes[action]);
  }

  protected accepterOffre(id: number) {
    this.envoyer(this.api.accepterOffre(id), 'Créneau accepté, rendez-vous créé.');
  }

  protected refuserOffre(id: number) {
    this.notifier.executer(this.api.refuserOffre(id), 'Offre refusée.', () => this.recharger());
  }

  protected basculerFauteuil(fauteuil: Fauteuil) {
    this.notifier.executer(
      this.api.basculerFauteuil(fauteuil),
      fauteuil.actif ? 'Fauteuil mis hors service.' : 'Fauteuil remis en service.',
      () => this.fauteuils.reload(),
    );
  }

  /** Every booking change can also move the waiting list and its offers. */
  private envoyer(action: Observable<RendezVous>, succes: string) {
    this.notifier.executer(action, succes, (rdv) => {
      this.dialog.closeAll();
      this.date.set(new Date(rdv.debut));
      this.recharger();
    });
  }

  private recharger() {
    this.rdv.reload();
    this.offres.reload();
    this.attente.reload();
    this.aPlanifier.reload();
  }
}
