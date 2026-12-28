export type StatutProthese =
  | 'EN_ATTENTE'
  | 'ACCEPTEE'
  | 'EN_FABRICATION'
  | 'CONTROLE'
  | 'PRETE'
  | 'LIVREE'
  | 'POSEE'
  | 'RETOUCHE'
  | 'ANNULEE';

export interface Laboratoire {
  id: number;
  nom: string;
  adresse: string | null;
  telephone: string | null;
  email: string | null;
  statut: 'EN_SERVICE' | 'SUSPENDU';
}

export interface CommandeProthese {
  id: number;
  patientId: string;
  /** Set when the order comes from an accepted plan. */
  planId: number | null;
  etapePlanId: number | null;
  dent: number | null;
  typeProthese: string | null;
  statut: StatutProthese;
  dateDemande: string;
  datePromesse: string | null;
  laboratoire: Laboratoire;
}
