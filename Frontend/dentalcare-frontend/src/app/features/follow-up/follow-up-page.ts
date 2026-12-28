import { DatePipe } from '@angular/common';
import { Component, TemplateRef, computed, inject, signal } from '@angular/core';
import { rxResource, toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { OdontogrammeApi } from '../../core/services/odontogramme-api';
import { Patients } from '../../core/services/patients';
import { Session } from '../../core/services/session';
import { SuiviApi } from '../../core/services/suivi-api';
import { Avatar } from '../../shared/components/avatar';
import { Icon } from '../../shared/components/icon';
import { LoadState } from '../../shared/components/load-state';
import { PageHeading } from '../../shared/components/page-heading';
import { StatusBadge } from '../../shared/components/status-badge';
import { StatutSuivi, Suivi } from '../../shared/models/suivi';
import { Notifier } from '../../shared/notifier';
import { LibellePipe } from '../../shared/pipes/libelle-pipe';
import { PersonnePipe } from '../../shared/pipes/personne-pipe';
import { valeurOu } from '../../shared/resource';
import { VerificationDialog } from './verification-dialog';

@Component({
  selector: 'app-follow-up-page',
  imports: [
    DatePipe,
    ReactiveFormsModule,
    MatDialogModule,
    Avatar,
    Icon,
    LoadState,
    PageHeading,
    StatusBadge,
    LibellePipe,
    PersonnePipe,
  ],
  templateUrl: './follow-up-page.html',
})
export class FollowUpPage {
  private readonly api = inject(SuiviApi);
  private readonly odontogrammes = inject(OdontogrammeApi);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  private readonly fb = inject(FormBuilder).nonNullable;
  protected readonly session = inject(Session);
  protected readonly patients = inject(Patients);

  protected readonly filtres: { libelle: string; statuts: StatutSuivi[] }[] = [
    { libelle: 'Tous', statuts: [] },
    { libelle: 'En alerte', statuts: ['EN_ALERTE'] },
    { libelle: 'En cours', statuts: ['ACTIF', 'PRIS_EN_CHARGE', 'SANS_REPONSE'] },
    { libelle: 'Clôturés', statuts: ['CLOTURE'] },
  ];
  protected readonly filtre = signal(this.filtres[0]);

  protected readonly suivis = rxResource({ stream: () => this.api.lister() });
  protected readonly protocoles = rxResource({ stream: () => this.api.protocoles() });

  protected readonly visibles = computed(() => {
    const { statuts } = this.filtre();
    return valeurOu(this.suivis, [])
      .filter((suivi) => !statuts.length || statuts.includes(suivi.statut))
      .sort((a, b) => b.id - a.id);
  });

  protected readonly choisiId = signal<number | null>(null);
  protected readonly choisi = computed(
    () => valeurOu(this.suivis, []).find((suivi) => suivi.id === this.choisiId()) ?? null,
  );
  protected readonly protocole = computed(
    () =>
      valeurOu(this.protocoles, []).find((item) => item.id === this.choisi()?.protocoleId) ?? null,
  );
  protected readonly reponses = rxResource({
    params: () => this.choisiId() ?? undefined,
    stream: ({ params }) => this.api.reponses(params),
  });

  protected readonly reponseForm = this.fb.group({
    jour: ['', Validators.required],
    questionId: ['', Validators.required],
    valeur: [0, [Validators.required, Validators.min(0), Validators.max(10)]],
  });

  protected readonly ouvertureForm = this.fb.group({
    patientId: ['', Validators.required],
    acteId: ['', Validators.required],
    protocoleId: ['', Validators.required],
  });
  private readonly patientOuverture = toSignal(this.ouvertureForm.controls.patientId.valueChanges, {
    initialValue: '',
  });
  protected readonly actes = rxResource({
    params: () => this.patientOuverture() || undefined,
    stream: ({ params }) => this.odontogrammes.actes(params),
  });

  protected ouvrir(template: TemplateRef<unknown>, suivi: Suivi) {
    this.choisiId.set(suivi.id);
    this.preparerReponse();
    this.dialog.open(template, { width: '580px', maxWidth: '95vw' });
  }

  protected ouvrirCreation(template: TemplateRef<unknown>) {
    this.ouvertureForm.reset({
      protocoleId: String(valeurOu(this.protocoles, [])[0]?.id ?? ''),
    });
    this.dialog.open(template, { width: '480px', maxWidth: '95vw' });
  }

  protected creer() {
    const { patientId, acteId, protocoleId } = this.ouvertureForm.getRawValue();
    this.notifier.executer(
      this.api.ouvrir({
        patientId,
        acteId: Number(acteId),
        protocoleId: Number(protocoleId),
      }),
      'Suivi ouvert.',
      () => {
        this.dialog.closeAll();
        this.suivis.reload();
      },
    );
  }

  protected repondre(suivi: Suivi) {
    const { jour, questionId, valeur } = this.reponseForm.getRawValue();
    this.notifier.executer(
      this.api.repondre(suivi.id, { jour: Number(jour), questionId: Number(questionId), valeur }),
      (reponse) =>
        reponse.alerteCreee
          ? 'Réponse enregistrée. La clinique est alertée.'
          : 'Réponse enregistrée.',
      () => {
        this.preparerReponse();
        this.reponses.reload();
        this.suivis.reload();
      },
    );
  }

  /** Looks for a missing answer, at a simulated date if needed: no answer opens a proposal. */
  protected verifier(suivi: Suivi) {
    this.dialog
      .open<VerificationDialog, Suivi, string>(VerificationDialog, {
        data: suivi,
        width: '480px',
        maxWidth: '95vw',
      })
      .afterClosed()
      .subscribe((message) => {
        if (message) {
          this.notifier.informer(message);
          this.suivis.reload();
        }
      });
  }

  protected changerStatut(suivi: Suivi, action: 'prendre-en-charge' | 'cloturer') {
    this.notifier.executer(
      this.api.changerStatut(suivi.id, action),
      action === 'cloturer' ? 'Suivi clôturé.' : 'Patient pris en charge.',
      () => this.suivis.reload(),
    );
  }

  private preparerReponse() {
    const protocole = this.protocole();
    this.reponseForm.reset({
      jour: String(protocole?.jours[0] ?? ''),
      questionId: String(protocole?.questions[0]?.id ?? ''),
      valeur: 0,
    });
  }
}
