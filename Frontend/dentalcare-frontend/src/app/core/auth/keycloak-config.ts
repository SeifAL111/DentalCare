import { InjectionToken } from '@angular/core';

export interface KeycloakSettings {
  url: string;
  realm: string;
  clientId: string;
}

/** Realm et client public déclarés dans keycloak/dentalcare-realm.json. */
export const KEYCLOAK_SETTINGS = new InjectionToken<KeycloakSettings>('KEYCLOAK_SETTINGS', {
  providedIn: 'root',
  factory: () => ({
    url: 'http://localhost:8180',
    realm: 'dentalcare',
    clientId: 'dentalcare-frontend',
  }),
});
