import { Component, inject } from '@angular/core';
import { from } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { Session } from '../../core/services/session';
import { Avatar } from '../../shared/components/avatar';
import { Icon } from '../../shared/components/icon';
import { PageHeading } from '../../shared/components/page-heading';
import { Panel } from '../../shared/components/panel';
import { ServicesStatus } from '../../shared/components/services-status';
import { Notifier } from '../../shared/notifier';

@Component({
  selector: 'app-settings-page',
  imports: [Avatar, Icon, PageHeading, Panel, ServicesStatus],
  template: `
    <app-page-heading titre="Paramètres" sousTitre="Votre compte et l’état de la plateforme." />
    <div class="two-columns">
      <app-panel titre="Compte" icon="shield-check">
        <div class="panel-body stack">
          <div class="row">
            <app-avatar [personne]="session.profil().nom" />
            <span>
              <b>{{ session.profil().nom }}</b><br />
              <span class="small muted"
                >{{ session.profil().id }}, {{ session.libelleRole() }}</span
              >
            </span>
          </div>
          <p class="small muted">
            Votre compte et votre rôle viennent de Keycloak. La Gateway et chaque service vérifient
            votre token à chaque demande.
          </p>
          <div class="row wrap">
            <button type="button" class="btn" (click)="session.deconnecter()">
              <app-icon name="log-out" />Déconnexion
            </button>
            <button type="button" class="btn btn-outline" (click)="copierToken()">
              Copier le token (Swagger)
            </button>
          </div>
        </div>
      </app-panel>
      @if (session.estEquipe()) {
        <app-services-status />
      }
    </div>
  `,
})
export class SettingsPage {
  private readonly auth = inject(AuthService);
  private readonly notifier = inject(Notifier);
  protected readonly session = inject(Session);

  /** For the "Authorize" button of Swagger, or for Postman. */
  protected copierToken() {
    this.notifier.executer(
      from(this.auth.token().then((token) => navigator.clipboard.writeText(token ?? ''))),
      'Token copié.',
    );
  }
}
