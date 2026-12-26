import { Component, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatMenuModule } from '@angular/material/menu';
import { MatToolbarModule } from '@angular/material/toolbar';
import { filter, map } from 'rxjs';
import { AuthService } from './core/auth/auth.service';
import { SERVICE_PAGES } from './shared/models/service-pages';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, MatToolbarModule, MatButtonModule, MatMenuModule],
  templateUrl: './app.html',
  styleUrl: './app.scss',
})
export class App {
  protected readonly auth = inject(AuthService);
  protected readonly pages = SERVICE_PAGES;
  /** Le menu « Services » n'est pas un lien : on le colore à la main. */
  protected readonly onService = toSignal(
    inject(Router).events.pipe(
      filter((event) => event instanceof NavigationEnd),
      map((event) => event.urlAfterRedirects.startsWith('/services')),
    ),
  );
  protected readonly copied = signal(false);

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
