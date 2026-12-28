import { DatePipe } from '@angular/common';
import { Component, computed, inject, linkedSignal, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { OdontogrammeApi } from '../../core/services/odontogramme-api';
import { Patients } from '../../core/services/patients';
import { PlanApi } from '../../core/services/plan-api';
import { Session } from '../../core/services/session';
import { Icon } from '../../shared/components/icon';
import { LoadState } from '../../shared/components/load-state';
import { PageHeading } from '../../shared/components/page-heading';
import { Panel } from '../../shared/components/panel';
import { EtatDent, TypeActe } from '../../shared/models/odontogramme';
import { Notifier } from '../../shared/notifier';
import { LibellePipe } from '../../shared/pipes/libelle-pipe';
import { PersonnePipe } from '../../shared/pipes/personne-pipe';
import { valeurOu } from '../../shared/resource';
import { DENTS_BAS, DENTS_HAUT } from '../../shared/rules';
import { prochainesEtapes } from '../treatment-plans/etapes-a-faire';

@Component({
  selector: 'app-odontogram-page',
  imports: [
    DatePipe,
    RouterLink,
    ReactiveFormsModule,
    Icon,
    LoadState,
    PageHeading,
    Panel,
    LibellePipe,
    PersonnePipe,
  ],
  templateUrl: './odontogram-page.html',
  styleUrl: './odontogram-page.scss',
})
export class OdontogramPage {
  private readonly api = inject(OdontogrammeApi);
  private readonly plansApi = inject(PlanApi);
  private readonly notifier = inject(Notifier);
  protected readonly session = inject(Session);
  private readonly fb = inject(FormBuilder).nonNullable;
  protected readonly patients = inject(Patients);

  protected readonly arcades = [
    { nom: 'Arcade supérieure', dents: DENTS_HAUT },
    { nom: 'Arcade inférieure', dents: DENTS_BAS },
  ];
  protected readonly etats: EtatDent[] = [
    'SAINE',
    'CARIEE',
    'OBTUREE',
    'COURONNE',
    'IMPLANT',
    'ABSENTE',
  ];
  protected readonly typesActe: TypeActe[] = [
    'DIAGNOSTIC_CARIE',
    'DETARTRAGE',
    'SOIN_CARIE',
    'DEVITALISATION',
    'EXTRACTION',
    'EMPREINTE',
    'IMPLANT',
    'POSE_COURONNE',
  ];

  /** Starts on the first patient once the list is loaded, then follows the user's choice. */
  protected readonly patientId = linkedSignal(() => this.patients.liste()[0]?.patientId);
  protected readonly dent = signal(36);

  protected readonly odontogramme = rxResource({
    params: () => this.patientId(),
    stream: ({ params }) => this.api.odontogramme(params),
  });
  protected readonly historique = rxResource({
    params: () => {
      const patientId = this.patientId();
      return patientId ? { patientId, dent: this.dent() } : undefined;
    },
    stream: ({ params }) => this.api.historique(params.patientId, params.dent),
  });
  protected readonly ordonnances = rxResource({
    params: () => this.patientId(),
    stream: ({ params }) => this.api.ordonnances(params),
  });

  private readonly plans = rxResource({
    params: () => this.patientId(),
    stream: ({ params }) => this.plansApi.lister(params),
  });
  /** The next possible step of each accepted plan: an act linked to it completes the step. */
  protected readonly etapes = computed(() => prochainesEtapes(valeurOu(this.plans, [])));

  private readonly etatParDent = computed(
    () =>
      new Map(
        this.odontogramme.hasValue()
          ? this.odontogramme.value().dents.map((dent) => [dent.dent, dent.etat])
          : [],
      ),
  );
  protected readonly evenements = computed(() =>
    this.historique.hasValue() ? [...this.historique.value().evenements].reverse() : [],
  );
  protected readonly listeOrdonnances = computed(() => valeurOu(this.ordonnances, []));

  protected readonly acteForm = this.fb.group({
    etapeId: [''],
    typeActe: ['DIAGNOSTIC_CARIE' as TypeActe],
    notes: [''],
  });
  protected readonly correctionForm = this.fb.group({
    etatCorrige: ['SAINE' as EtatDent],
    motif: ['', Validators.required],
  });

  protected etatDe(dent: number): EtatDent {
    return this.etatParDent().get(dent) ?? 'SAINE';
  }

  /** The step already says which act and which tooth. */
  protected suivreEtape(etapeId: string) {
    const etape = this.etapes().find((e) => String(e.etape.id) === etapeId)?.etape;
    if (etape) {
      const typeActe = etape.acteCode === 'DEVIT' ? 'DEVITALISATION' : etape.acteCode;
      this.acteForm.patchValue({ typeActe: typeActe as TypeActe });
      if (etape.dent) {
        this.dent.set(etape.dent);
      }
    }
  }

  protected enregistrerActe(patientId: string) {
    const { etapeId, typeActe, notes } = this.acteForm.getRawValue();
    this.notifier.executer(
      this.api.enregistrerActe({
        patientId,
        dentisteId: this.session.profil().id,
        dent: this.dent(),
        typeActe,
        notes: notes || null,
        etapePlanId: etapeId ? Number(etapeId) : null,
      }),
      etapeId
        ? 'Acte enregistré. Le plan et le suivi sont mis à jour par RabbitMQ.'
        : 'Acte enregistré.',
      () => {
        this.acteForm.reset();
        this.recharger();
      },
    );
  }

  protected corriger(patientId: string) {
    this.notifier.executer(
      this.api.corriger(patientId, this.dent(), {
        ...this.correctionForm.getRawValue(),
        dentisteId: this.session.profil().id,
      }),
      'Correction enregistrée dans l’historique.',
      () => {
        this.correctionForm.reset();
        this.recharger();
      },
    );
  }

  private recharger() {
    this.odontogramme.reload();
    this.historique.reload();
    // The step is completed by an event, just after the answer.
    setTimeout(() => this.plans.reload(), 1500);
  }
}
