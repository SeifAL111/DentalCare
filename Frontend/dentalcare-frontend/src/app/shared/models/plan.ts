export type StatutPlan = 'BROUILLON' | 'PROPOSE' | 'ACCEPTE' | 'EN_COURS' | 'TERMINE' | 'ABANDONNE';
export type StatutEtape = 'PLANIFIEE' | 'EN_ATTENTE_CICATRISATION' | 'REALISEE' | 'ANNULEE';

export interface ActeCatalogue {
  code: string;
  libelle: string;
  dureeMinutes: number;
  tarif: number;
  delaiCicatrisationJours: number;
  competenceRequise: string | null;
}

export interface EtapePlan {
  id: number;
  ordre: number;
  acteCode: string;
  dent: number | null;
  statut: StatutEtape;
  /** The step is possible again from this day: the same tooth is healing. */
  bloqueeJusquau: string | null;
}

export interface Devis {
  id: number;
  planId: number;
  montantTotal: number;
  accepteLe: string | null;
  /** Account that accepted, or that recorded the agreement. Null on older quotes. */
  acceptePar: string | null;
  accord: 'PATIENT' | 'CLINIQUE' | null;
}

export interface Plan {
  id: number;
  patientId: string;
  statut: StatutPlan;
  creeLe: string;
  misAJourLe: string;
  etapes: EtapePlan[];
  devis: Devis | null;
  /** Why the laboratory or the agenda refused, which cancelled the acceptance. */
  motifRefusLabo: string | null;
  motifRefusAgenda: string | null;
}

export interface NouveauPlan {
  patientId: string;
  etapes: { ordre: number; acteCode: string; dent: number | null }[];
}
