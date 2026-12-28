import { Injectable, inject } from '@angular/core';
import {
  Conversation,
  EntreeAudit,
  MessageConversation,
  MessagePatient,
  Proposition,
  StatutProposition,
} from '../../shared/models/coordination';
import { ApiClient } from './api-client';

/** Service Coordination Intelligente. */
@Injectable({ providedIn: 'root' })
export class CoordinationApi {
  private readonly api = inject(ApiClient);

  propositions(statut: StatutProposition | '' = '') {
    return this.api.get<Proposition[]>('/api/propositions', { statut });
  }

  /** The service reads who decides from the token. */
  decider(id: number, decision: 'approuver' | 'rejeter') {
    return this.api.patch<Proposition>(`/api/propositions/${id}/${decision}`);
  }

  /** Messages written to the patients. A patient must ask for their own. */
  messages(patientId: string | null = null) {
    return this.api.get<MessagePatient[]>('/api/notifications', { patientId });
  }

  conversations() {
    return this.api.get<Conversation[]>('/api/assistant/conversations');
  }

  /** Unlike the list, the detail contains the messages. */
  conversation(id: number) {
    return this.api.get<Conversation>(`/api/assistant/conversations/${id}`);
  }

  ouvrirConversation(conversation: { patientId: string; sujet: string; message: string }) {
    return this.api.post<Conversation>('/api/assistant/conversations', conversation);
  }

  envoyerMessage(id: number, auteur: string, contenu: string) {
    return this.api.post<MessageConversation>(`/api/assistant/conversations/${id}/messages`, {
      auteur,
      contenu,
    });
  }

  audit() {
    return this.api.get<EntreeAudit[]>('/api/audit');
  }
}
