import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Notifications } from '../../core/services/notifications';
import { Session } from '../../core/services/session';
import { Icon } from '../../shared/components/icon';
import { LoadState } from '../../shared/components/load-state';
import { PageHeading } from '../../shared/components/page-heading';
import { Panel } from '../../shared/components/panel';

@Component({
  selector: 'app-notifications-page',
  imports: [RouterLink, Icon, LoadState, PageHeading, Panel],
  template: `
    <app-page-heading titre="Notifications" [sousTitre]="sousTitre()">
      <button
        type="button"
        class="btn btn-outline"
        [disabled]="!notifications.nonLues().length"
        (click)="notifications.toutMarquerLu()"
      >
        <app-icon name="check" />Tout marquer comme lu
      </button>
    </app-page-heading>
    <app-panel [titre]="session.estPatient() ? 'Messages de la clinique' : 'À traiter'" icon="bell">
      <app-load-state [source]="notifications.source" service="Notifications" />
      @if (notifications.source.hasValue()) {
        @for (item of notifications.liste(); track item.id) {
          <a class="list-row" [routerLink]="item.path">
            <span class="icon-box" [class]="item.couleur"><app-icon [name]="item.icon" /></span>
            <span class="grow">
              <b>{{ item.titre }}</b>
              <br /><span class="muted">{{ item.texte }}</span>
            </span>
            @if (!notifications.estLue(item.id)) {
              <span class="badge-status">Nouveau</span>
            }
          </a>
        } @empty {
          <p class="empty">
            {{ session.estPatient() ? 'Aucun message.' : 'Rien à traiter pour le moment.' }}
          </p>
        }
      }
    </app-panel>
  `,
})
export class NotificationsPage {
  protected readonly notifications = inject(Notifications);
  protected readonly session = inject(Session);
  protected readonly sousTitre = computed(() =>
    this.session.estPatient()
      ? 'Les messages que la clinique vous a écrits.'
      : 'Ce qui attend une action de votre part.',
  );

  constructor() {
    this.notifications.source.reload();
  }
}
