export type StatutProposition = 'EN_ATTENTE' | 'APPROUVEE' | 'REJETEE';

export type TypeProposition =
  'REPORTER_POSE' | 'RELANCER_LABORATOIRE' | 'PREVENIR_PATIENT' | 'RELANCER_PATIENT';

export interface Proposition {
  id: number;
  patientId: string;
  serviceCible: string;
  titre: string;
  description: string;
  statut: StatutProposition;
  creeLe: string;
  decideLe: string | null;
  decidePar: string | null;
  /** Null for a plan read from a dentist's note, or a proposal written by hand. */
  type: TypeProposition | null;
  /** What the approval did. */
  resultat: string | null;
  /** Chosen by the language model, or by the fixed rule that replaces it. */
  origine: 'IA' | 'REGLE' | null;
  raison: string | null;
  /** Sent to the patient once the proposal is approved. */
  messagePatient: string | null;
}

export interface MessagePatient {
  id: number;
  patientId: string;
  sujet: string;
  contenu: string;
  statut: 'DANS_APPLICATION' | 'EMAIL_ENVOYE' | 'EMAIL_ECHEC';
  creeLe: string;
}

export interface MessageConversation {
  id: number;
  auteur: string;
  contenu: string;
  envoyeLe: string;
}

export interface Conversation {
  id: number;
  patientId: string;
  sujet: string;
  creeLe: string;
  messages: MessageConversation[];
}

export interface EntreeAudit {
  id: number;
  horodatage: string;
  action: string;
  acteur: string;
  propositionId: number | null;
  conversationId: number | null;
  detail: string | null;
}
