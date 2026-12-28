import { Pipe, PipeTransform } from '@angular/core';
import { libelle } from '../labels';

@Pipe({ name: 'libelle' })
export class LibellePipe implements PipeTransform {
  transform(code: string | null | undefined): string {
    return libelle(code);
  }
}
