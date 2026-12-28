import { Component, input } from '@angular/core';
import { Icon } from './icon';
import { IconName } from './icons';

/** White card with a title. Project `[panelAction]` to fill the right side of the header. */
@Component({
  selector: 'app-panel',
  imports: [Icon],
  template: `
    <section class="panel">
      <div class="panel-header">
        <h2>
          @if (icon(); as nom) {
            <app-icon [name]="nom" />
          }
          {{ titre() }}
        </h2>
        <ng-content select="[panelAction]" />
      </div>
      <ng-content />
    </section>
  `,
  host: { class: 'block' },
})
export class Panel {
  readonly titre = input.required<string>();
  readonly icon = input<IconName>();
}
