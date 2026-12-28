import { Injectable, inject } from '@angular/core';
import {
  ActeAPlanifier,
  Creneau,
  Disponibilite,
  Fauteuil,
  InscriptionAttente,
  OffreCreneau,
  RendezVous,
} from '../../shared/models/agenda';
import { ApiClient } from './api-client';

/** Service Agenda Clinique. */
@Injectable({ providedIn: 'root' })
export class AgendaApi {
  private readonly api = inject(ApiClient);

  rendezVous(filtres: { patientId?: string | null; date?: string } = {}) {
    return this.api.get<RendezVous[]>('/api/rdv', filtres);
  }

  /** Filled by the `plan.accepte` event, emptied when a slot is booked. */
  aPlanifier() {
    return this.api.get<ActeAPlanifier[]>('/api/rdv/a-planifier');
  }

  creneaux(acte: string, date: string, praticien = '') {
    return this.api.get<Creneau[]>('/api/creneaux', { acte, date, praticien, jours: 1 });
  }

  reserver(patientId: string, creneau: Creneau, motif: string | null) {
    const { praticienId, fauteuilId, acteCode, debut } = creneau;
    return this.api.post<RendezVous>('/api/rdv', {
      patientId,
      praticienId,
      fauteuilId,
      acteCode,
      debut,
      motif,
    });
  }

  reserverUrgence(patientId: string, motif: string | null) {
    return this.api.post<RendezVous>('/api/rdv/urgence', { patientId, motif });
  }

  changerStatut(id: number, action: 'annuler' | 'terminer' | 'absent') {
    return this.api.patch<RendezVous>(`/api/rdv/${id}/${action}`);
  }

  fauteuils() {
    return this.api.get<Fauteuil[]>('/api/fauteuils');
  }

  basculerFauteuil(fauteuil: Fauteuil) {
    const action = fauteuil.actif ? 'hors-service' : 'en-service';
    return this.api.patch<Fauteuil>(`/api/fauteuils/${fauteuil.id}/${action}`);
  }

  disponibilites() {
    return this.api.get<Disponibilite[]>('/api/disponibilites');
  }

  listeAttente() {
    return this.api.get<InscriptionAttente[]>('/api/liste-attente');
  }

  inscrire(patientId: string, acteCode: string) {
    return this.api.post<InscriptionAttente>('/api/liste-attente', { patientId, acteCode });
  }

  desinscrire(id: number) {
    return this.api.delete<InscriptionAttente>(`/api/liste-attente/${id}`);
  }

  offres(patientId: string | null = null) {
    return this.api.get<OffreCreneau[]>('/api/offres', { patientId, statut: 'EN_ATTENTE' });
  }

  accepterOffre(id: number) {
    return this.api.post<RendezVous>(`/api/offres/${id}/accepter`, null);
  }

  refuserOffre(id: number) {
    return this.api.post<OffreCreneau>(`/api/offres/${id}/refuser`, null);
  }
}
