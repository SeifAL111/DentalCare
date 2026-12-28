import { Injectable, computed, inject } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { map } from 'rxjs';
import { valeurOu } from '../../shared/resource';
import { DossierApi } from './dossier-api';
import { Session } from './session';

/**
 * Patients known to the clinic. No service owns patient identities yet, so the list comes from the
 * medical records.
 */
@Injectable({ providedIn: 'root' })
export class Patients {
  private readonly dossiers = inject(DossierApi);
  private readonly session = inject(Session);

  /** Medical records are reserved to the clinic team, so nothing is asked for the other roles. */
  readonly source = rxResource({
    params: () => this.session.estEquipe() || undefined,
    stream: () => this.dossiers.lister('', 0, 100).pipe(map((page) => page.contenu)),
  });

  readonly liste = computed(() =>
    [...valeurOu(this.source, [])].sort((a, b) => a.patientId.localeCompare(b.patientId)),
  );
}
