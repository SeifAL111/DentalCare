import { Pipe, PipeTransform } from '@angular/core';
import { nomPersonne } from '../labels';

@Pipe({ name: 'personne' })
export class PersonnePipe implements PipeTransform {
  transform(id: string | null | undefined): string {
    return nomPersonne(id);
  }
}
