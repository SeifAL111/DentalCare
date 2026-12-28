import { Component, inject } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { catchError, forkJoin, map, of } from 'rxjs';
import { messageErreur } from '../../core/services/api-error';
import { ApiClient } from '../../core/services/api-client';
import { Icon } from './icon';
import { Panel } from './panel';

/** One cheap read per service, through the gateway. */
const SERVICES = [
  { nom: 'Dossier Médical', path: '/api/dossiers?taille=1' },
  { nom: 'Plan de Traitement', path: '/api/actes-catalogue' },
  { nom: 'Agenda Clinique', path: '/api/fauteuils' },
  { nom: 'Odontogramme et Actes', path: '/api/ordonnances?patientId=verification' },
  { nom: 'Laboratoire et Prothèses', path: '/api/laboratoires' },
  { nom: 'Suivi Post-opératoire', path: '/api/protocoles' },
  { nom: 'Coordination Intelligente', path: '/api/audit' },
];

/** Shows which microservices answer through the API Gateway. */
@Component({
  selector: 'app-services-status',
  imports: [Icon, Panel],
  template: `
    <app-panel titre="État des services" icon="server">
      <button
        panelAction
        type="button"
        class="btn btn-outline btn-sm"
        [disabled]="etats.isLoading()"
        (click)="etats.reload()"
      >
        <app-icon name="refresh-cw" />Actualiser
      </button>
      <ul class="panel-body lines">
        @for (service of etats.value(); track service.nom) {
          <li>
            <span>
              {{ service.nom }}
              @if (service.erreur) {
                <br /><span class="small muted">{{ service.erreur }}</span>
              }
            </span>
            <span class="badge-status" [class]="service.erreur ? 'danger' : 'success'">
              {{ service.erreur ? 'Indisponible' : 'En ligne' }}
            </span>
          </li>
        } @empty {
          <li class="muted">Vérification en cours…</li>
        }
      </ul>
    </app-panel>
  `,
})
export class ServicesStatus {
  private readonly api = inject(ApiClient);

  protected readonly etats = rxResource({
    stream: () =>
      forkJoin(
        SERVICES.map(({ nom, path }) =>
          this.api.get<unknown>(path).pipe(
            map(() => ({ nom, erreur: '' })),
            catchError((error: unknown) => of({ nom, erreur: messageErreur(error) })),
          ),
        ),
      ),
  });
}
