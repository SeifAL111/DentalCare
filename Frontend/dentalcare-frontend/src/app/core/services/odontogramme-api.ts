import { Injectable, inject } from '@angular/core';
import {
  ActeRealise,
  EtatDent,
  EvenementDentaire,
  HistoriqueDent,
  Odontogramme,
  Ordonnance,
  TypeActe,
} from '../../shared/models/odontogramme';
import { ApiClient } from './api-client';

/** Service Odontogramme et Actes. */
@Injectable({ providedIn: 'root' })
export class OdontogrammeApi {
  private readonly api = inject(ApiClient);

  odontogramme(patientId: string) {
    return this.api.get<Odontogramme>(`/api/odontogrammes/${encodeURIComponent(patientId)}`);
  }

  historique(patientId: string, dent: number) {
    return this.api.get<HistoriqueDent>(
      `/api/odontogrammes/${encodeURIComponent(patientId)}/dents/${dent}/historique`,
    );
  }

  corriger(
    patientId: string,
    dent: number,
    correction: { etatCorrige: EtatDent; dentisteId: string; motif: string },
  ) {
    return this.api.post<EvenementDentaire>(
      `/api/odontogrammes/${encodeURIComponent(patientId)}/dents/${dent}/corrections`,
      correction,
    );
  }

  actes(patientId: string) {
    return this.api.get<ActeRealise[]>('/api/actes', { patientId });
  }

  enregistrerActe(acte: {
    patientId: string;
    dentisteId: string;
    dent: number;
    typeActe: TypeActe;
    notes: string | null;
    /** Links the act to its plan: the step is then completed by the `acte.realise` event. */
    etapePlanId: number | null;
  }) {
    return this.api.post<ActeRealise>('/api/actes', acte);
  }

  ordonnances(patientId: string) {
    return this.api.get<Ordonnance[]>('/api/ordonnances', { patientId });
  }
}
