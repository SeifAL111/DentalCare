export type StatutSuivi = 'ACTIF' | 'EN_ALERTE' | 'PRIS_EN_CHARGE' | 'CLOTURE' | 'SANS_REPONSE';

export interface Suivi {
  id: number;
  patientId: string;
  /** Null when the follow-up was opened by a plan step. */
  acteId: number | null;
  etapePlanId: number | null;
  renforce: boolean;
  statut: StatutSuivi;
  protocoleId: number;
  acteCode: string;
  dateOuverture: string;
}

export interface Protocole {
  id: number;
  acteCode: string;
  jours: number[];
  consignes: string;
  questions: { id: number; libelle: string; seuilAlerte: number }[];
}

export interface ReponseSuivi {
  id: number;
  jour: number;
  valeur: number;
  recueLe: string;
  questionId: number;
  questionLibelle: string;
  alerteCreee: boolean;
  motifAlerte: string | null;
}
