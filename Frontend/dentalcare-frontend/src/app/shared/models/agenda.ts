export type StatutRdv = 'CONFIRME' | 'DEPLACE' | 'ANNULE' | 'TERMINE' | 'ABSENT';
export type JourSemaine =
  'MONDAY' | 'TUESDAY' | 'WEDNESDAY' | 'THURSDAY' | 'FRIDAY' | 'SATURDAY' | 'SUNDAY';

export interface RendezVous {
  id: number;
  patientId: string;
  praticienId: string;
  fauteuilId: number;
  fauteuilNumero: string;
  acteCode: string;
  debut: string;
  fin: string;
  dureeMinutes: number;
  statut: StatutRdv;
  urgence: boolean;
  motif: string | null;
  etapePlanId: number | null;
}

/** Step of an accepted plan, received from RabbitMQ, that has no booking yet. */
export interface ActeAPlanifier {
  id: number;
  planId: number;
  patientId: string;
  acteCode: string;
  recuLe: string;
  etapeId: number | null;
  prothesePreteLe: string | null;
}

export interface Creneau {
  praticienId: string;
  fauteuilId: number;
  fauteuilNumero: string;
  salle: string;
  acteCode: string;
  debut: string;
  fin: string;
  dureeMinutes: number;
}

export interface Fauteuil {
  id: number;
  numero: string;
  salle: string;
  actif: boolean;
}

export interface Disponibilite {
  id: number;
  praticienId: string;
  jour: JourSemaine;
  debut: string;
  fin: string;
}

export interface InscriptionAttente {
  id: number;
  patientId: string;
  acteCode: string;
  praticienId: string | null;
  inscritLe: string;
  statut: 'EN_ATTENTE' | 'SERVIE' | 'ANNULEE';
}

export interface OffreCreneau {
  id: number;
  patientId: string;
  acteCode: string;
  praticienId: string;
  debut: string;
  fin: string;
  expireLe: string;
  statut: 'EN_ATTENTE' | 'ACCEPTEE' | 'REFUSEE' | 'EXPIREE' | 'ANNULEE';
}
