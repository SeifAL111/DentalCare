import { Injectable, computed, inject, signal } from '@angular/core';
import Keycloak from 'keycloak-js';
import { KEYCLOAK_SETTINGS } from './keycloak-config';

/** Client des rôles dans Keycloak, lus par la Gateway et les services. */
const ROLES_CLIENT = 'dentalcare-gateway';

const ROLES = [
  ['admin', 'Administrateur'], ['dentiste', 'Dentiste'], ['assistant', 'Assistant'],
  ['prothesiste', 'Prothésiste'], ['patient', 'Patient'],
] as const;

/**
 * Authentification Keycloak (chapitre 8) : login par redirection (Authorization Code + PKCE),
 * puis le token JWT est ajouté à chaque appel vers l'API Gateway par authInterceptor.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly settings = inject(KEYCLOAK_SETTINGS);
  private readonly keycloak = new Keycloak(this.settings);

  readonly username = signal<string>('');
  readonly roles = signal<string[]>([]);
  readonly isAdmin = computed(() => this.roles().includes('admin'));
  readonly isPatient = computed(() => this.roles().includes('patient'));
  readonly isProthesiste = computed(() => this.roles().includes('prothesiste'));
  /** Voit toute l'application. Un patient et un prothésiste ont seulement quelques pages. */
  readonly isEquipe = computed(() => !this.isPatient() && !this.isProthesiste());
  readonly roleLabel = computed(() => ROLES.find(([role]) => this.roles().includes(role))?.[1] ?? 'Utilisateur');

  /** Keycloak ne répond pas : l'application affiche un message au lieu d'une page blanche. */
  readonly unreachable = signal(false);

  /** Appelée au démarrage de l'application : redirige vers Keycloak si l'utilisateur n'est pas connecté. */
  async init(): Promise<void> {
    try {
      // login-required redirige tout de suite : on vérifie d'abord que Keycloak répond
      await fetch(`${this.settings.url}/realms/${this.settings.realm}`, {
        mode: 'no-cors',
        signal: AbortSignal.timeout(5000),
      });
      await this.keycloak.init({
        onLoad: 'login-required',
        pkceMethod: 'S256',
        checkLoginIframe: false,
      });
      this.refreshProfile();
    } catch (err) {
      console.error('Connexion à Keycloak impossible', err);
      this.unreachable.set(true);
    }
  }

  /** Renvoie un token valide (rafraîchi s'il expire dans moins de 30 s). */
  async token(): Promise<string | undefined> {
    try {
      await this.keycloak.updateToken(30);
    } catch {
      await this.keycloak.login();
    }
    this.refreshProfile();
    return this.keycloak.token;
  }

  logout(): void {
    this.keycloak.logout({ redirectUri: window.location.origin });
  }

  private refreshProfile(): void {
    const parsed = this.keycloak.tokenParsed as
      | { preferred_username?: string; resource_access?: Record<string, { roles?: string[] }> }
      | undefined;
    this.username.set(parsed?.preferred_username ?? '');
    this.roles.set(parsed?.resource_access?.[ROLES_CLIENT]?.roles ?? []);
  }
}
