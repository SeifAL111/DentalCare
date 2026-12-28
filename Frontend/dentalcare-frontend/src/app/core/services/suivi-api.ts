import { Injectable, inject } from '@angular/core';
import { Protocole, ReponseSuivi, Suivi } from '../../shared/models/suivi';
import { ApiClient } from './api-client';

/** Service Suivi Post-opératoire. */
@Injectable({ providedIn: 'root' })
export class SuiviApi {
  private readonly api = inject(ApiClient);

  alertes() {
    return this.api.get<Suivi[]>('/api/suivis/alertes');
  }

  lister() {
    return this.api.get<Suivi[]>('/api/suivis');
  }

  protocoles() {
    return this.api.get<Protocole[]>('/api/protocoles');
  }

  ouvrir(suivi: { patientId: string; acteId: number; protocoleId: number }) {
    return this.api.post<Suivi>('/api/suivis', suivi);
  }

  reponses(id: number) {
    return this.api.get<ReponseSuivi[]>(`/api/suivis/${id}/reponses`);
  }

  repondre(id: number, reponse: { jour: number; questionId: number; valeur: number }) {
    return this.api.post<ReponseSuivi>(`/api/suivis/${id}/reponses`, reponse);
  }

  changerStatut(id: number, action: 'prendre-en-charge' | 'cloturer') {
    return this.api.patch<Suivi>(`/api/suivis/${id}/${action}`);
  }
}
