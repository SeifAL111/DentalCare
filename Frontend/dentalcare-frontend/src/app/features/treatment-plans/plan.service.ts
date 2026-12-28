import { Injectable, inject } from '@angular/core';
import { ApiClient } from '../../core/services/api-client';
import { catchError, map, of, throwError } from 'rxjs';
import { Acte, ActeAPlanifier, CreatePlanRequest, Echeance, Etape, Facture, Plan, RendezVous, Suivi } from './plan.models';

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

  /** Plan accepté : l'agenda réserve toutes les séances. S'il ne peut pas, le plan reste accepté. */
  reserverSeances(id: number) {
    return this.api.patch<Plan>(`/api/plans/${id}/reserver-seances`, {});
  }

  realiserEtape(id: number, etapeId: number) {
    return this.api.post<Facture>(`/api/plans/${id}/etapes/${etapeId}/realiser`, {});
  }

  /** Le dentiste confirme lui-même que la dent est cicatrisée. */
  debloquerEtape(id: number, etapeId: number) {
    return this.api.patch<Etape>(`/api/plans/${id}/etapes/${etapeId}/debloquer`, {});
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

  /** Effet de l'événement « plan.accepte » : actes que l'agenda doit planifier pour ce plan. */
  actesAPlanifier(planId: number) {
    return this.api
      .get<ActeAPlanifier[]>('/api/rdv/a-planifier')
      .pipe(map((actes) => actes.filter((acte) => acte.planId === planId)));
  }

  rendezVous(patientId: string) {
    return this.api.get<RendezVous[]>(`/api/rdv?patientId=${encodeURIComponent(patientId)}`);
  }

  /** Effet de l'événement « plan.etape.realisee ». Le service répond 404 si le patient n'a aucun suivi. */
  suivis(patientId: string) {
    return this.api
      .get<Suivi[]>(`/api/suivis/patient/${encodeURIComponent(patientId)}`)
      .pipe(catchError((err) => (err.status === 404 ? of([]) : throwError(() => err))));
  }

  cloturerSuivi(id: number) {
    return this.api.patch<Suivi>(`/api/suivis/${id}/cloturer`, {});
  }

  /** Identifiants des patients qui ont un dossier médical (suggestions du formulaire). */
  patients() {
    return this.api
      .get<{ contenu: { patientId: string }[] }>('/api/dossiers')
      .pipe(map((page) => page.contenu.map((dossier) => dossier.patientId)));
  }
}
