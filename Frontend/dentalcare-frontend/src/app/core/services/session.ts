import { Injectable, computed, inject } from '@angular/core';
import { AuthService } from '../auth/auth.service';
import { Role } from '../navigation';

/** Keycloak role → role used by the screens. The first match wins, so `ahmed` (admin + user) is an admin. */
const ROLES_KEYCLOAK: [string, Role][] = [
  ['admin', 'ADMIN'],
  ['dentiste', 'DENTISTE'],
  ['assistant', 'SECRETAIRE'],
  ['prothesiste', 'LABORATOIRE'],
  ['patient', 'PATIENT'],
];

/**
 * Who is signed in, read from the Keycloak token.
 * It only decides what the screens show: the gateway and every service check the token again.
 */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly auth = inject(AuthService);

  /** The old `user` role has the same rights as a dentist in the services. */
  readonly role = computed<Role>(
    () => ROLES_KEYCLOAK.find(([code]) => this.auth.roles().includes(code))?.[1] ?? 'DENTISTE',
  );
  /** The services store the account name as the author of an act, a message or a decision. */
  readonly profil = computed(() => ({
    id: this.auth.username(),
    nom: nomCompte(this.auth.username()),
  }));
  readonly libelleRole = this.auth.roleLabel;

  readonly estPatient = computed(() => this.role() === 'PATIENT');
  /** The clinic team. A patient and a laboratory technician only reach a few endpoints. */
  readonly estEquipe = computed(() => !this.estPatient() && this.role() !== 'LABORATOIRE');
  /** Clinical decisions: complete a step, record an act, close a follow-up. */
  readonly peutSoigner = computed(() => this.role() === 'DENTISTE' || this.role() === 'ADMIN');
  /** Every DELETE is reserved to the administrator. */
  readonly peutSupprimer = computed(() => this.role() === 'ADMIN');
  /** Set when the screens must be limited to one patient's own data. */
  readonly patientId = computed(() => (this.estPatient() ? this.auth.username() : null));

  deconnecter() {
    this.auth.logout();
  }
}

/** `patient-paul-henry` → `Paul Henry`, `amine` → `Amine`. */
function nomCompte(compte: string): string {
  return compte
    .replace(/^patient-/, '')
    .split('-')
    .map((mot) => mot.charAt(0).toUpperCase() + mot.slice(1))
    .join(' ');
}
