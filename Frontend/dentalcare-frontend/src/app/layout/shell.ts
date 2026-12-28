import { DatePipe } from '@angular/common';
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { NAVIGATION, peutAcceder } from '../core/navigation';
import { Notifications } from '../core/services/notifications';
import { Patients } from '../core/services/patients';
import { Session } from '../core/services/session';
import { Avatar } from '../shared/components/avatar';
import { Icon } from '../shared/components/icon';
import { nomPersonne } from '../shared/labels';
import { PersonnePipe } from '../shared/pipes/personne-pipe';

/** Sidebar, top bar and page area shared by every screen. */
@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, DatePipe, Avatar, Icon, PersonnePipe],
  templateUrl: './shell.html',
})
export class Shell {
  private readonly router = inject(Router);
  private readonly patients = inject(Patients);
  protected readonly session = inject(Session);
  protected readonly notifications = inject(Notifications);

  protected readonly aujourdhui = new Date();
  protected readonly reduite = signal(false);
  protected readonly menuOuvert = signal(false);
  protected readonly recherche = signal('');

  protected readonly groupes = computed(() => {
    const visibles = NAVIGATION.filter((item) => peutAcceder(this.session.role(), item.path));
    return [
      { titre: 'Espace de soins', items: visibles.filter((item) => item.groupe === 'soins') },
      { titre: 'Gestion', items: visibles.filter((item) => item.groupe === 'gestion') },
    ];
  });

  protected readonly peutChercher = computed(() => peutAcceder(this.session.role(), '/dossiers'));

  protected readonly resultats = computed(() => {
    const texte = this.recherche().trim().toLowerCase();
    return texte
      ? this.patients
          .liste()
          .filter((dossier) => nomPersonne(dossier.patientId).toLowerCase().includes(texte))
          .slice(0, 6)
      : [];
  });

  constructor() {
    // Events reach the services through RabbitMQ, so the bell has to ask for them.
    const horloge = setInterval(() => this.notifications.source.reload(), 20_000);
    inject(DestroyRef).onDestroy(() => clearInterval(horloge));
  }

  protected ouvrirDossier(id: number) {
    this.recherche.set('');
    void this.router.navigate(['/dossiers'], { queryParams: { dossier: id } });
  }

  /** On a phone the sidebar covers the page, so the same button closes it instead. */
  protected basculerBarre() {
    if (this.menuOuvert()) {
      this.menuOuvert.set(false);
    } else {
      this.reduite.update((reduite) => !reduite);
    }
  }
}
