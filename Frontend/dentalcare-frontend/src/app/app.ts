import { NgTemplateOutlet } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatMenuModule } from '@angular/material/menu';
import { filter } from 'rxjs';
import { AuthService } from './core/auth/auth.service';
import { SERVICE_PAGES } from './shared/models/service-pages';

/** Les pages des microservices, rangées selon le travail de la clinique. */
const MENU = [
  { titre: 'Agenda', cles: ['a-planifier', 'rendez-vous', 'fauteuils'] },
  { titre: 'Soins', cles: ['dossiers', 'actes'] },
  { titre: 'Suivi', cles: ['suivis', 'suivis-en-alerte', 'protocoles'] },
  { titre: 'Laboratoire', cles: ['protheses', 'protheses-en-retard', 'laboratoires'] },
  { titre: 'Coordination', cles: ['propositions', 'messages-patients', 'audit'] },
].map(({ titre, cles }) => ({ titre, pages: cles.map((cle) => SERVICE_PAGES.find((page) => page.key === cle)!) }));

const MENU_PATIENT = [
  { titre: 'Mon suivi', pages: MENU.flatMap((g) => g.pages).filter((p) => ['rendez-vous', 'messages-patients'].includes(p.key)) },
];

@Component({
  selector: 'app-root',
  imports: [NgTemplateOutlet, RouterOutlet, RouterLink, RouterLinkActive, MatButtonModule, MatMenuModule],
  templateUrl: './app.html',
  styleUrl: './app.scss',
})
export class App {
  protected readonly auth = inject(AuthService);
  /** Le menu suit le rôle ; la vraie protection est dans la Gateway et dans les services. */
  protected readonly menu = computed(() =>
    this.auth.isPatient() ? MENU_PATIENT : this.auth.isProthesiste() ? MENU.filter((g) => g.titre === 'Laboratoire') : MENU,
  );
  protected readonly copied = signal(false);
  /** Téléphone : le menu s'ouvre par-dessus la page. */
  protected readonly menuOuvert = signal(false);

  constructor() {
    inject(Router)
      .events.pipe(filter((event) => event instanceof NavigationEnd), takeUntilDestroyed())
      .subscribe(() => {
        this.menuOuvert.set(false);
        window.scrollTo?.(0, 0);
      });
  }

  protected retry(): void {
    window.location.reload();
  }

  /** Pour le bouton « Authorize » de Swagger ou pour Postman. */
  protected async copyToken(): Promise<void> {
    await navigator.clipboard.writeText((await this.auth.token()) ?? '');
    this.copied.set(true);
    setTimeout(() => this.copied.set(false), 2500);
  }
}
