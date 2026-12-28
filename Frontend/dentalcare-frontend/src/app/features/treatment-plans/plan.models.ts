/** Contrat JSON de plan-traitement (voir Swagger : /docs/plan-traitement/api-docs). */
export type StatutPlan = 'BROUILLON' | 'PROPOSE' | 'ACCEPTE' | 'EN_COURS' | 'TERMINE' | 'ABANDONNE';
export type StatutEtape = 'PLANIFIEE' | 'EN_ATTENTE_CICATRISATION' | 'REALISEE' | 'ANNULEE';

export interface Etape {
  id: number;
  ordre: number;
  acteCode: string;
  dent: number | null;
  statut: StatutEtape;
  /** Date à partir de laquelle l'étape redevient possible (cicatrisation de la même dent). */
  bloqueeJusquau: string | null;
}

export interface Devis {
  id: number;
  planId: number;
  montantTotal: number;
  accepteLe: string | null;
  /** Compte qui a accepté, ou qui a enregistré l'accord. Null pour un ancien devis. */
  acceptePar: string | null;
  accord: 'PATIENT' | 'CLINIQUE' | null;
}

export interface Plan {
  id: number;
  patientId: string;
  statut: StatutPlan;
  creeLe: string;
  misAJourLe: string;
  etapes: Etape[];
  devis: Devis | null;
  /** Pourquoi le laboratoire a refusé la commande ; l'acceptation du plan a alors été annulée. */
  motifRefusLabo: string | null;
  /** Pourquoi l'agenda n'a pas pu réserver les séances ; même effet. */
  motifRefusAgenda: string | null;
}

export interface Facture {
  id: number;
  planId: number;
  etapeId: number;
  montant: number;
  emiseLe: string;
}

export interface Echeance {
  id: number;
  montant: number;
  dateLimite: string;
  reglee: boolean;
  /** ANNULEE : non réglée quand le plan a été abandonné. */
  statut: 'A_REGLER' | 'REGLEE' | 'ANNULEE';
}

export interface Acte {
  code: string;
  libelle: string;
  dureeMinutes: number;
  tarif: number;
  delaiCicatrisationJours: number | null;
  competenceRequise: string | null;
}

export interface EtapeRequest {
  ordre: number;
  acteCode: string;
  dent: number | null;
}

export interface CreatePlanRequest {
  patientId: string;
  etapes: EtapeRequest[];
}

/** agenda-clinique : acte d'un plan accepté, sans rendez-vous pour l'instant. */
export interface ActeAPlanifier {
  id: number;
  planId: number;
  patientId: string;
  acteCode: string;
  recuLe: string;
  /** Étape du plan ; null pour un acte reçu avant l'ajout de ce champ. */
  etapeId: number | null;
}

/** agenda-clinique : rendez-vous réservé. */
export interface RendezVous {
  id: number;
  acteCode: string;
  debut: string;
  statut: string;
  etapePlanId: number | null;
}

/** suivi-postoperatoire : acteId vient de l'odontogramme, etapePlanId du plan (null hors plan). */
export interface Suivi {
  id: number;
  patientId: string;
  acteId: number | null;
  etapePlanId: number | null;
  acteCode: string;
  renforce: boolean;
  statut: string;
  dateOuverture: string;
}
