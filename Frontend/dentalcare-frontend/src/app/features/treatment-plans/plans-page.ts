import { DatePipe } from '@angular/common';
import { Component, DestroyRef, TemplateRef, computed, inject, signal } from '@angular/core';
import { rxResource, takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormArray, FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { Router, RouterLink } from '@angular/router';
import { timer } from 'rxjs';
import { Patients } from '../../core/services/patients';
import { PlanApi } from '../../core/services/plan-api';
import { Session } from '../../core/services/session';
import { AccordDevis } from '../../shared/components/accord-devis';
import { Avatar } from '../../shared/components/avatar';
import { Icon } from '../../shared/components/icon';
import { LoadState } from '../../shared/components/load-state';
import { PageHeading } from '../../shared/components/page-heading';
import { StatusBadge } from '../../shared/components/status-badge';
import { libelle } from '../../shared/labels';
import { Plan, StatutEtape, StatutPlan } from '../../shared/models/plan';
import { Notifier } from '../../shared/notifier';
import { MontantPipe } from '../../shared/pipes/montant-pipe';
import { PersonnePipe } from '../../shared/pipes/personne-pipe';
import { valeurOu } from '../../shared/resource';
import { DENTS_FDI, progressionPlan } from '../../shared/rules';
import { ConfirmData, ConfirmDialog } from '../../shared/ui/confirm-dialog';
import { NoteDialog } from '../coordination/note-dialog';
import { BouchePatient } from '../odontogram/bouche-patient';

@Component({
  selector: 'app-plans-page',
  imports: [
    DatePipe,
    RouterLink,
    ReactiveFormsModule,
    MatDialogModule,
    AccordDevis,
    Avatar,
    BouchePatient,
    Icon,
    LoadState,
    PageHeading,
    StatusBadge,
    MontantPipe,
    PersonnePipe,
  ],
  templateUrl: './plans-page.html',
})
export class PlansPage {
  private readonly api = inject(PlanApi);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  private readonly notifier = inject(Notifier);
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly destroyRef = inject(DestroyRef);
  protected readonly session = inject(Session);
  protected readonly patients = inject(Patients);

  protected readonly filtres: { libelle: string; statuts: StatutPlan[] }[] = [
    { libelle: 'Tous', statuts: [] },
    { libelle: 'À valider', statuts: ['BROUILLON', 'PROPOSE'] },
    { libelle: 'En cours', statuts: ['ACCEPTE', 'EN_COURS'] },
    { libelle: 'Terminés', statuts: ['TERMINE', 'ABANDONNE'] },
  ];
  protected readonly dents = DENTS_FDI;
  protected readonly progression = progressionPlan;

  protected readonly plans = rxResource({
    params: () => ({ patientId: this.session.patientId() }),
    stream: ({ params }) => this.api.lister(params.patientId),
  });
  /** Prices for the creation form. The services refuse this list to a patient. */
  protected readonly catalogue = rxResource({
    params: () => this.session.estEquipe() || undefined,
    stream: () => this.api.catalogue(),
  });

  protected readonly filtre = signal(this.filtres[0]);
  protected readonly visibles = computed(() => {
    const { statuts } = this.filtre();
    return valeurOu(this.plans, [])
      .filter((plan) => !statuts.length || statuts.includes(plan.statut))
      .sort((a, b) => b.id - a.id);
  });

  /** A patient reads their plan here. The team opens the full page, with the actions. */
  private readonly choisiId = signal<number | null>(null);
  protected readonly choisi = computed(() =>
    valeurOu(this.plans, []).find((plan) => plan.id === this.choisiId()),
  );

  protected readonly formulaire = this.fb.group({
    patientId: ['', Validators.required],
    etapes: this.fb.array([this.nouvelleEtape()]),
  });

  private readonly saisie = toSignal(this.formulaire.valueChanges, {
    initialValue: this.formulaire.value,
  });
  protected readonly patientSaisi = computed(() => this.saisie().patientId || null);
  /** The step being filled in: a tooth picked on the arch goes to it. */
  protected readonly etapeActive = signal(0);
  protected readonly dentActive = computed(
    () => Number(this.saisie().etapes?.[this.etapeActive()]?.dent) || null,
  );
  protected readonly etapesSaisies = computed(() =>
    (this.saisie().etapes ?? []).map((etape) => ({
      acteCode: etape.acteCode || 'ACTE_A_CHOISIR',
      dent: Number(etape.dent) || null,
      statut: 'PLANIFIEE' as StatutEtape,
    })),
  );

  protected choisirDent(dent: number | null) {
    this.formulaire.controls.etapes
      .at(this.etapeActive())
      .patchValue({ dent: dent ? String(dent) : '' });
  }

  protected get etapes(): FormArray {
    return this.formulaire.controls.etapes;
  }

  protected libelleActe(code: string): string {
    return (
      valeurOu(this.catalogue, []).find((acte) => acte.code === code)?.libelle ?? libelle(code)
    );
  }

  protected totalEstime(): number {
    const tarifs = new Map(valeurOu(this.catalogue, []).map((acte) => [acte.code, acte.tarif]));
    return this.formulaire.controls.etapes.controls.reduce(
      (total, etape) => total + (tarifs.get(etape.controls.acteCode.value) ?? 0),
      0,
    );
  }

  protected ouvrir(template: TemplateRef<unknown>, plan: Plan) {
    this.choisiId.set(plan.id);
    this.dialog.open(template, { width: '620px', maxWidth: '95vw' });
  }

  protected accepter(plan: Plan) {
    const montant = new MontantPipe().transform(plan.devis?.montantTotal);
    this.dialog
      .open<ConfirmDialog, ConfirmData, boolean>(ConfirmDialog, {
        data: {
          title: 'Accepter ce devis ?',
          text: `Plan n° ${plan.id}, ${montant}. Après votre accord, la clinique organise vos rendez-vous et prévient le laboratoire.`,
          action: 'Oui, j’accepte',
        },
      })
      .afterClosed()
      .subscribe((oui) => {
        if (!oui) return;
        this.notifier.executer(
          this.api.accepter(plan.id),
          'Devis accepté. La clinique va organiser vos rendez-vous.',
          (accepte) => {
            this.plans.update((plans) => plans?.map((p) => (p.id === accepte.id ? accepte : p)));
            // The laboratory can still refuse, by RabbitMQ: read the plan again just after
            timer(2500)
              .pipe(takeUntilDestroyed(this.destroyRef))
              .subscribe(() => this.plans.reload());
          },
        );
      });
  }

  protected ouvrirCreation(template: TemplateRef<unknown>) {
    this.formulaire.controls.etapes.clear();
    this.ajouterEtape();
    this.formulaire.controls.patientId.setValue('');
    this.dialog.open(template, { width: '760px', maxWidth: '95vw' });
  }

  /** The Clinique agent reads the note; the proposal is then approved in the coordination page. */
  protected depuisUneNote() {
    this.dialog
      .open<NoteDialog, void, boolean>(NoteDialog, { width: '520px', maxWidth: '95vw' })
      .afterClosed()
      .subscribe((envoyee) => {
        if (envoyee) {
          void this.router.navigate(['/coordination'], { queryParams: { agent: 'CLINIQUE' } });
        }
      });
  }

  protected ajouterEtape() {
    this.formulaire.controls.etapes.push(this.nouvelleEtape());
    this.etapeActive.set(this.formulaire.controls.etapes.length - 1);
  }

  protected retirerEtape(index: number) {
    this.formulaire.controls.etapes.removeAt(index);
    this.etapeActive.update((active) =>
      Math.min(active, this.formulaire.controls.etapes.length - 1),
    );
  }

  protected creer() {
    const { patientId, etapes } = this.formulaire.getRawValue();
    const plan = {
      patientId,
      etapes: etapes.map(({ acteCode, dent }, index) => ({
        ordre: index + 1,
        acteCode,
        dent: dent ? Number(dent) : null,
      })),
    };
    this.notifier.executer(this.api.creer(plan), 'Plan créé en brouillon.', ({ id }) => {
      this.dialog.closeAll();
      void this.router.navigate(['/plans', id]);
    });
  }

  private nouvelleEtape() {
    return this.fb.group({ acteCode: ['', Validators.required], dent: [''] });
  }
}
