import { Injectable, inject } from '@angular/core';
import {
  AccesDossier,
  Allergie,
  Antecedent,
  CategorieAllergie,
  Dossier,
  DossierDetail,
  FacteursRisque,
  PageDossiers,
  Severite,
  TypeAntecedent,
  VerificationMedicament,
} from '../../shared/models/dossier';
import { ApiClient } from './api-client';

/** Service Dossier Médical. */
@Injectable({ providedIn: 'root' })
export class DossierApi {
  private readonly api = inject(ApiClient);

  lister(recherche = '', page = 0, taille = 20) {
    return this.api.get<PageDossiers>('/api/dossiers', { recherche, page, taille });
  }

  consulter(id: number) {
    return this.api.get<DossierDetail>(`/api/dossiers/${id}`);
  }

  creer(dossier: { patientId: string; groupeSanguin: string | null; observations: string | null }) {
    return this.api.post<Dossier>('/api/dossiers', dossier);
  }

  ajouterAllergie(
    id: number,
    allergie: {
      substance: string;
      categorie: CategorieAllergie;
      severite: Severite;
      reaction: string | null;
    },
  ) {
    return this.api.post<Allergie>(`/api/dossiers/${id}/allergies`, allergie);
  }

  declarerAucuneAllergie(id: number) {
    return this.api.patch<Dossier>(`/api/dossiers/${id}/declarer-aucune-allergie`);
  }

  ajouterAntecedent(
    id: number,
    antecedent: { type: TypeAntecedent; description: string; facteurRisque: string | null },
  ) {
    return this.api.post<Antecedent>(`/api/dossiers/${id}/antecedents`, antecedent);
  }

  facteursRisque(id: number) {
    return this.api.get<FacteursRisque>(`/api/dossiers/${id}/facteurs-risque`);
  }

  verifierMedicament(id: number, medicament: string) {
    return this.api.post<VerificationMedicament>(
      `/api/dossiers/${id}/contre-indications/verifier`,
      { medicament },
    );
  }

  journalAcces(id: number) {
    return this.api.get<AccesDossier[]>(`/api/dossiers/${id}/journal-acces`);
  }
}
