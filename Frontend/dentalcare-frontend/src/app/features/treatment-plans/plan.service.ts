import { Injectable, inject } from '@angular/core';
import { ApiClient } from '../../core/services/api-client';
import { Acte, CreatePlanRequest, Echeance, Facture, Plan } from './plan.models';

/** Appels du microservice plan-traitement, via l'API Gateway (routes /api/plans et /api/actes-catalogue). */
@Injectable({ providedIn: 'root' })
export class PlanService {
  private readonly api = inject(ApiClient);

  list(patientId?: string) {
    const query = patientId ? `?patientId=${encodeURIComponent(patientId)}` : '';
    return this.api.get<Plan[]>(`/api/plans${query}`);
  }

  get(id: number) {
    return this.api.get<Plan>(`/api/plans/${id}`);
  }

  create(request: CreatePlanRequest) {
    return this.api.post<Plan>('/api/plans', request);
  }

  /** proposer | accepter | demarrer | abandonner */
  transition(id: number, action: 'proposer' | 'accepter' | 'demarrer' | 'abandonner') {
    return this.api.patch<Plan>(`/api/plans/${id}/${action}`, {});
  }

  realiserEtape(id: number, etapeId: number) {
    return this.api.post<Facture>(`/api/plans/${id}/etapes/${etapeId}/realiser`, {});
  }

  factures(id: number) {
    return this.api.get<Facture[]>(`/api/plans/${id}/factures`);
  }

  echeancier(id: number) {
    return this.api.get<Echeance[]>(`/api/plans/${id}/echeancier`);
  }

  delete(id: number) {
    return this.api.delete<void>(`/api/plans/${id}`);
  }

  catalogue() {
    return this.api.get<Acte[]>('/api/actes-catalogue');
  }
}
