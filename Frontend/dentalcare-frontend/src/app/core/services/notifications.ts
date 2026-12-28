import { Injectable, computed, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { Observable, catchError, forkJoin, map, of } from 'rxjs';
import { nomPersonne } from '../../shared/labels';
import { valeurOu } from '../../shared/resource';
import { IconName } from '../../shared/components/icons';
import { peutAcceder } from '../navigation';
import { AgendaApi } from './agenda-api';
import { CoordinationApi } from './coordination-api';
import { LaboratoireApi } from './laboratoire-api';
import { Session } from './session';
import { SuiviApi } from './suivi-api';

export interface Notification {
  id: string;
  titre: string;
  texte: string;
  path: string;
  icon: IconName;
  couleur: '' | 'orange' | 'purple' | 'green';
}

const STORAGE_KEY = 'dentalcare.notifications-lues';

/**
 * What needs attention: the messages of a patient, or the open work of the team gathered from the
 * services. Read marks are kept in the browser.
 */
@Injectable({ providedIn: 'root' })
export class Notifications {
  private readonly session = inject(Session);
  private readonly suivis = inject(SuiviApi);
  private readonly coordination = inject(CoordinationApi);
  private readonly laboratoire = inject(LaboratoireApi);
  private readonly agenda = inject(AgendaApi);
  private readonly lues = signal<string[]>(lireLues());

  readonly source = rxResource({
    params: () => ({ role: this.session.role(), patientId: this.session.patientId() }),
    stream: ({ params }) => {
      if (params.patientId) {
        return this.messages(params.patientId);
      }
      const pour = (path: string, liste: () => Observable<Notification[]>) =>
        peutAcceder(params.role, path)
          ? // One service being down must not hide what the others report.
            liste().pipe(catchError(() => of<Notification[]>([])))
          : of<Notification[]>([]);

      return forkJoin([
        pour('/suivi', () => this.alertes()),
        pour('/agenda', () => this.offres()),
        pour('/coordination', () => this.propositions()),
        pour('/laboratoire', () => this.retards()),
      ]).pipe(map((listes) => listes.flat()));
    },
  });

  readonly liste = computed(() => valeurOu(this.source, []));
  readonly nonLues = computed(() => this.liste().filter((n) => !this.lues().includes(n.id)));

  estLue(id: string): boolean {
    return this.lues().includes(id);
  }

  toutMarquerLu() {
    const ids = this.liste().map((n) => n.id);
    this.lues.set(ids);
    localStorage.setItem(STORAGE_KEY, JSON.stringify(ids));
  }

  private messages(patientId: string): Observable<Notification[]> {
    return this.coordination.messages(patientId).pipe(
      map((messages) =>
        messages.map((message) => ({
          id: `message-${message.id}`,
          titre: message.sujet,
          texte: message.contenu,
          path: '/agenda',
          icon: 'bell',
          couleur: '',
        })),
      ),
    );
  }

  private alertes(): Observable<Notification[]> {
    return this.suivis.alertes().pipe(
      map((suivis) =>
        suivis.map((suivi) => ({
          id: `suivi-${suivi.id}`,
          titre: 'Alerte post-opératoire',
          texte: `${nomPersonne(suivi.patientId)} : une réponse dépasse le seuil d’alerte.`,
          path: '/suivi',
          icon: 'heart-pulse',
          couleur: 'orange',
        })),
      ),
    );
  }

  private offres(): Observable<Notification[]> {
    return this.agenda.offres().pipe(
      map((offres) =>
        offres.map((offre) => ({
          id: `offre-${offre.id}`,
          titre: 'Créneau libéré proposé',
          texte: `${nomPersonne(offre.patientId)} : réponse attendue avant expiration.`,
          path: '/agenda',
          icon: 'calendar-days',
          couleur: 'green',
        })),
      ),
    );
  }

  private propositions(): Observable<Notification[]> {
    return this.coordination.propositions('EN_ATTENTE').pipe(
      map((propositions) =>
        propositions.map((proposition) => ({
          id: `proposition-${proposition.id}`,
          titre: 'Proposition à valider',
          texte: `${nomPersonne(proposition.patientId)} : ${proposition.titre}`,
          path: '/coordination',
          icon: 'sparkles',
          couleur: 'purple',
        })),
      ),
    );
  }

  private retards(): Observable<Notification[]> {
    return this.laboratoire.enRetard().pipe(
      map((commandes) =>
        commandes.map((commande) => ({
          id: `commande-${commande.id}`,
          titre: 'Prothèse en retard',
          texte: `Commande n° ${commande.id} : ${commande.typeProthese ?? 'type non précisé'}`,
          path: '/laboratoire',
          icon: 'flask-conical',
          couleur: '',
        })),
      ),
    );
  }
}

function lireLues(): string[] {
  try {
    const lues: unknown = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? '[]');
    return Array.isArray(lues) ? lues : [];
  } catch {
    return [];
  }
}
