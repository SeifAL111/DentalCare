import { DatePipe } from '@angular/common';
import { Component, input } from '@angular/core';
import { Devis } from '../models/plan';
import { PersonnePipe } from '../pipes/personne-pipe';

/** Who accepted the quote, and when. A quote accepted before this was recorded only has a date. */
@Component({
  selector: 'app-accord-devis',
  imports: [DatePipe, PersonnePipe],
  template: `
    @if (devis()?.accepteLe; as date) {
      @switch (devis()?.accord) {
        @case ('PATIENT') {
          Accepté par le patient le {{ date | date: 'd MMMM y' }}
        }
        @case ('CLINIQUE') {
          Accord donné à la clinique le {{ date | date: 'd MMMM y' }}, enregistré par
          {{ devis()?.acceptePar | personne }}
        }
        @default {
          Accepté le {{ date | date: 'd MMMM y' }}
        }
      }
    }
  `,
})
export class AccordDevis {
  readonly devis = input<Devis | null>();
}
