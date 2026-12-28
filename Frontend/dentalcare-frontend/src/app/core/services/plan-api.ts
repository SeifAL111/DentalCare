import { Injectable, inject } from '@angular/core';
import { ActeCatalogue, NouveauPlan, Plan } from '../../shared/models/plan';
import { ApiClient } from './api-client';

/** Service Plan de Traitement. The detail page uses PlanService, which also follows the events. */
@Injectable({ providedIn: 'root' })
export class PlanApi {
  private readonly api = inject(ApiClient);

  catalogue() {
    return this.api.get<ActeCatalogue[]>('/api/actes-catalogue');
  }

  lister(patientId: string | null = null) {
    return this.api.get<Plan[]>('/api/plans', { patientId });
  }

  creer(plan: NouveauPlan) {
    return this.api.post<Plan>('/api/plans', plan);
  }

  /** A patient accepts their own quote; the service refuses any other plan. */
  accepter(id: number) {
    return this.api.patch<Plan>(`/api/plans/${id}/accepter`, {});
  }
}
