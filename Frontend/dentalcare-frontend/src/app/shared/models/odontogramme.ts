export type EtatDent = 'SAINE' | 'CARIEE' | 'OBTUREE' | 'ABSENTE' | 'IMPLANT' | 'COURONNE';
export type TypeActe =
  | 'DIAGNOSTIC_CARIE'
  | 'DETARTRAGE'
  | 'SOIN_CARIE'
  | 'DEVITALISATION'
  | 'EXTRACTION'
  | 'EMPREINTE'
  | 'IMPLANT'
  | 'POSE_COURONNE';

export interface DentEtat {
  dent: number;
  etat: EtatDent;
  derniereModification: string | null;
}

export interface Odontogramme {
  patientId: string;
  etatAu: string;
  dents: DentEtat[];
}

export interface EvenementDentaire {
  id: number;
  dent: number;
  type: string;
  etatResultant: EtatDent;
  date: string;
  acteId: number | null;
  commentaire: string | null;
}

export interface HistoriqueDent {
  dent: number;
  etatActuel: EtatDent;
  evenements: EvenementDentaire[];
}

export interface ActeRealise {
  id: number;
  patientId: string;
  dentisteId: string;
  dent: number;
  typeActe: TypeActe;
  date: string;
  notes: string | null;
  etapePlanId: number | null;
}

export interface Ordonnance {
  id: number;
  patientId: string;
  dentisteId: string;
  date: string;
  lignes: { medicament: string; posologie: string; duree: string }[];
}
