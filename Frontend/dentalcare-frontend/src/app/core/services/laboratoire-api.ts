import { Injectable, inject } from '@angular/core';
import { CommandeProthese, Laboratoire, StatutProthese } from '../../shared/models/laboratoire';
import { ApiClient } from './api-client';

/** Service Laboratoire et Prothèses. */
@Injectable({ providedIn: 'root' })
export class LaboratoireApi {
  private readonly api = inject(ApiClient);

  laboratoires() {
    return this.api.get<Laboratoire[]>('/api/laboratoires');
  }

  /** A suspended laboratory refuses new orders, which cancels the acceptance of a plan. */
  basculer(laboratoire: Laboratoire) {
    const action = laboratoire.statut === 'EN_SERVICE' ? 'suspendre' : 'reprendre';
    return this.api.patch<Laboratoire>(`/api/laboratoires/${laboratoire.id}/${action}`);
  }

  commandes() {
    return this.api.get<CommandeProthese[]>('/api/protheses');
  }

  enRetard() {
    return this.api.get<CommandeProthese[]>('/api/protheses/en-retard');
  }

  changerStatut(id: number, statut: StatutProthese) {
    return this.api.patch<CommandeProthese>(`/api/protheses/${id}/statut`, null, { statut });
  }

  demanderRetouche(id: number, motif: string) {
    return this.api.post<unknown>(`/api/protheses/${id}/retouches`, null, { motif });
  }
}
