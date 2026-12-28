import { Component, input } from '@angular/core';

@Component({
  selector: 'app-page-heading',
  template: `
    <div class="page-heading">
      <div>
        <h1>{{ titre() }}</h1>
        <p>{{ sousTitre() }}</p>
      </div>
      <ng-content />
    </div>
  `,
})
export class PageHeading {
  readonly titre = input.required<string>();
  readonly sousTitre = input.required<string>();
}
