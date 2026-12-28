import { Pipe, PipeTransform } from '@angular/core';

const FORMAT = new Intl.NumberFormat('fr-FR', {
  minimumFractionDigits: 3,
  maximumFractionDigits: 3,
});

/** Tunisian dinars, with the three decimals used by the services. */
@Pipe({ name: 'montant' })
export class MontantPipe implements PipeTransform {
  transform(montant: number | null | undefined): string {
    return montant === null || montant === undefined ? '—' : `${FORMAT.format(montant)} DT`;
  }
}
