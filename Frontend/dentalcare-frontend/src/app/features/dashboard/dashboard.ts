import { DatePipe } from '@angular/common';
import { Component, computed, inject } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { peutAcceder } from '../../core/navigation';
import { AgendaApi } from '../../core/services/agenda-api';
import { CoordinationApi } from '../../core/services/coordination-api';
import { LaboratoireApi } from '../../core/services/laboratoire-api';
import { PlanApi } from '../../core/services/plan-api';
import { Patients } from '../../core/services/patients';
import { Session } from '../../core/services/session';
import { SuiviApi } from '../../core/services/suivi-api';
import { Avatar } from '../../shared/components/avatar';
import { Icon } from '../../shared/components/icon';
import { IconName } from '../../shared/components/icons';
import { LoadState } from '../../shared/components/load-state';
import { PageHeading } from '../../shared/components/page-heading';
import { Panel } from '../../shared/components/panel';
import { ServicesStatus } from '../../shared/components/services-status';
import { StatusBadge } from '../../shared/components/status-badge';
import { LibellePipe } from '../../shared/pipes/libelle-pipe';
import { PersonnePipe } from '../../shared/pipes/personne-pipe';
import { valeurOu } from '../../shared/resource';
import { dateIso, progressionPlan } from '../../shared/rules';

@Component({
  selector: 'app-dashboard',
  imports: [
    RouterLink,
    DatePipe,
    Avatar,
    Icon,
    LoadState,
    PageHeading,
    Panel,
    ServicesStatus,
    StatusBadge,
    LibellePipe,
    PersonnePipe,
  ],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.scss',
})
export class Dashboard {
  private readonly agendaApi = inject(AgendaApi);
  private readonly planApi = inject(PlanApi);
  private readonly suiviApi = inject(SuiviApi);
  private readonly laboratoireApi = inject(LaboratoireApi);
  private readonly coordinationApi = inject(CoordinationApi);
  protected readonly patients = inject(Patients);
  protected readonly session = inject(Session);

  protected readonly aujourdhui = new Date();
  protected readonly progression = progressionPlan;

  /** Today's bookings for the team, all the coming ones for a patient. */
  protected readonly rdv = rxResource({
    params: () => this.siAutorise('/agenda'),
    stream: ({ params }) =>
      this.agendaApi.rendezVous(
        params.patientId ? { patientId: params.patientId } : { date: dateIso(this.aujourdhui) },
      ),
  });
  protected readonly plans = rxResource({
    params: () => this.siAutorise('/plans'),
    stream: ({ params }) => this.planApi.lister(params.patientId),
  });
  protected readonly alertes = rxResource({
    params: () => this.siAutorise('/suivi'),
    stream: () => this.suiviApi.alertes(),
  });
  protected readonly retards = rxResource({
    params: () => this.siAutorise('/laboratoire'),
    stream: () => this.laboratoireApi.enRetard(),
  });
  protected readonly propositions = rxResource({
    params: () => this.siAutorise('/coordination'),
    stream: () => this.coordinationApi.propositions('EN_ATTENTE'),
  });
  protected readonly audit = rxResource({
    params: () => this.siAutorise('/coordination'),
    stream: () => this.coordinationApi.audit(),
  });

  protected readonly rdvDuJour = computed(() =>
    valeurOu(this.rdv, [])
      .filter((rdv) => rdv.statut !== 'ANNULE' && rdv.statut !== 'DEPLACE')
      .filter((rdv) => !this.session.estPatient() || new Date(rdv.fin) >= this.aujourdhui)
      .sort((a, b) => a.debut.localeCompare(b.debut)),
  );
  protected readonly plansActifs = computed(() =>
    valeurOu(this.plans, []).filter(
      (plan) => plan.statut === 'EN_COURS' || plan.statut === 'ACCEPTE',
    ),
  );

  protected readonly titreRdv = computed(() =>
    this.session.estPatient() ? 'Mes prochains rendez-vous' : 'Rendez-vous du jour',
  );

  /** A dash means the service has not answered, which is not the same as zero. */
  protected readonly chiffres = computed(() => {
    const cartes: {
      titre: string;
      valeur: number | string;
      note: string;
      path: string;
      icon: IconName;
      couleur: string;
    }[] = [
      {
        titre: 'Dossiers patients',
        valeur: this.patients.source.hasValue() ? this.patients.liste().length : '—',
        note: 'dans le Dossier Médical',
        path: '/dossiers',
        icon: 'users',
        couleur: '',
      },
      {
        titre: this.titreRdv(),
        valeur: this.rdv.hasValue() ? this.rdvDuJour().length : '—',
        note: 'dans l’Agenda Clinique',
        path: '/agenda',
        icon: 'calendar-days',
        couleur: 'green',
      },
      {
        titre: 'Plans en cours',
        valeur: this.plans.hasValue() ? this.plansActifs().length : '—',
        note: 'acceptés ou démarrés',
        path: '/plans',
        icon: 'clipboard-list',
        couleur: 'purple',
      },
      {
        titre: 'Prothèses en retard',
        valeur: this.retards.hasValue() ? this.retards.value().length : '—',
        note: 'date promise dépassée',
        path: '/laboratoire',
        icon: 'flask-conical',
        couleur: 'orange',
      },
      {
        titre: 'Alertes post-opératoires',
        valeur: this.alertes.hasValue() ? this.alertes.value().length : '—',
        note: 'à prendre en charge',
        path: '/suivi',
        icon: 'heart-pulse',
        couleur: 'orange',
      },
    ];
    return cartes.filter((carte) => this.peutVoir(carte.path));
  });

  protected peutVoir(path: string): boolean {
    return peutAcceder(this.session.role(), path);
  }

  /** Returning undefined keeps a resource idle, so hidden panels do not call their service. */
  private siAutorise(path: string) {
    return this.peutVoir(path) ? { patientId: this.session.patientId() } : undefined;
  }
}
