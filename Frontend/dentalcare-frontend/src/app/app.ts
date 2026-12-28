import { Component, inject } from '@angular/core';
import { AuthService } from './core/auth/auth.service';
import { Shell } from './layout/shell';
import { Icon } from './shared/components/icon';

@Component({
  selector: 'app-root',
  imports: [Icon, Shell],
  templateUrl: './app.html',
})
export class App {
  protected readonly auth = inject(AuthService);

  protected reessayer() {
    window.location.reload();
  }
}
