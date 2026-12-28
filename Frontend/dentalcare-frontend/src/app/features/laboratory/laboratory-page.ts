import { DatePipe } from '@angular/common';
import { Component, TemplateRef, computed, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { RouterLink } from '@angular/router';
import { LaboratoireApi } from '../../core/services/laboratoire-api';
import { Session } from '../../core/services/session';
import { Icon } from '../../shared/components/icon';
import { LoadState } from '../../shared/components/load-state';
import { PageHeading } from '../../shared/components/page-heading';
import { Panel } from '../../shared/components/panel';
import { StatusBadge } from '../../shared/components/status-badge';
import { libelle } from '../../shared/labels';
import { CommandeProthese, Laboratoire, StatutProthese } from '../../shared/models/laboratoire';
import { Notifier } from '../../shared/notifier';
import { LibellePipe } from '../../shared/pipes/libelle-pipe';
import { PersonnePipe } from '../../shared/pipes/personne-pipe';
import { valeurOu } from '../../shared/resource';
import { ETAPES_LABO, retouchePossible, statutLaboSuivant } from '../../shared/rules';
import { CommandeDialog } from './commande-dialog';

@Component({
  selector: 'app-laboratory-page',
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
  templateUrl: './laboratory-page.html',
  styleUrl: './laboratory-page.scss',
})
export class LaboratoryPage {
  private readonly api = inject(LaboratoireApi);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  private readonly fb = inject(FormBuilder).nonNullable;
  protected readonly session = inject(Session);

  protected readonly suivant = statutLaboSuivant;
  protected readonly retouchePossible = retouchePossible;

  protected readonly laboratoires = rxResource({ stream: () => this.api.laboratoires() });
  protected readonly commandes = rxResource({ stream: () => this.api.commandes() });
  private readonly retards = rxResource({ stream: () => this.api.enRetard() });

  protected readonly seulementRetards = signal(false);
  private readonly idsEnRetard = computed(
    () => new Set(valeurOu(this.retards, []).map((commande) => commande.id)),
  );
  protected readonly nombreRetards = computed(() => this.idsEnRetard().size);
  protected readonly colonnes = computed(() => {
    const visibles = valeurOu(this.commandes, []).filter(
      (commande) => !this.seulementRetards() || this.enRetard(commande),
    );
    return (
      ETAPES_LABO.map((statut) => ({
        statut,
        commandes: visibles.filter((commande) => commande.statut === statut),
      }))
        // An order is cancelled with its plan: rare, so the column only shows when it is useful.
        .filter(({ statut, commandes }) => statut !== 'ANNULEE' || commandes.length)
    );
  });

  protected readonly retoucheForm = this.fb.group({ motif: ['', Validators.required] });
  protected readonly aRetoucher = signal<CommandeProthese | null>(null);

  protected enRetard(commande: CommandeProthese): boolean {
    return this.idsEnRetard().has(commande.id);
  }

  protected avancer(commande: CommandeProthese, statut: StatutProthese) {
    this.notifier.executer(
      this.api.changerStatut(commande.id, statut),
      `Commande n° ${commande.id} : ${libelle(statut).toLowerCase()}.`,
      () => this.recharger(),
    );
  }

  /** The order can follow a plan step. A promised date in the past makes it late at once. */
  protected commander() {
    this.dialog
      .open<CommandeDialog, void, string>(CommandeDialog, { width: '480px', maxWidth: '95vw' })
      .afterClosed()
      .subscribe((message) => {
        if (message) {
          this.notifier.informer(message);
          this.recharger();
        }
      });
  }

  protected basculer(laboratoire: Laboratoire) {
    this.notifier.executer(
      this.api.basculer(laboratoire),
      laboratoire.statut === 'EN_SERVICE'
        ? 'Laboratoire suspendu : il ne reçoit plus de commande.'
        : 'Laboratoire de nouveau en service.',
      () => this.laboratoires.reload(),
    );
  }

  protected ouvrirRetouche(template: TemplateRef<unknown>, commande: CommandeProthese) {
    this.aRetoucher.set(commande);
    this.retoucheForm.reset();
    this.dialog.open(template, { width: '460px', maxWidth: '95vw' });
  }

  protected demanderRetouche(commande: CommandeProthese) {
    this.notifier.executer(
      this.api.demanderRetouche(commande.id, this.retoucheForm.getRawValue().motif),
      'Retouche demandée au laboratoire.',
      () => {
        this.dialog.closeAll();
        this.recharger();
      },
    );
  }

  private recharger() {
    this.commandes.reload();
    this.retards.reload();
  }
}
