import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { AuthService } from './core/auth/auth.service';

describe('App', () => {
  let auth: AuthService;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    auth = TestBed.inject(AuthService);
  });

  function afficher(...roles: string[]): HTMLElement {
    auth.roles.set(roles);
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }
  const menu = (...roles: string[]) =>
    [...afficher(...roles).querySelectorAll('.nav-item')].map((lien) => lien.textContent?.trim());

  it('explains when Keycloak does not answer', () => {
    auth.unreachable.set(true);
    const page = afficher();
    expect(page.textContent).toContain('Connexion à Keycloak impossible');
    expect(page.querySelector('button')?.textContent?.trim()).toBe('Réessayer');
    expect(page.querySelector('nav')).toBeNull();
  });

  it('shows every page to the administrator and the dentist', () => {
    expect(menu('admin', 'user')).toHaveLength(10);
    expect(menu('dentiste')).toHaveLength(10);
    expect(menu('user')).toHaveLength(10);
    expect(menu('assistant')).toHaveLength(10);
  });

  it('limits the menu to what the services answer to the role in the token', () => {
    expect(menu('patient')).toEqual([
      'Tableau de bord',
      'Plans & devis',
      'Agenda clinique',
      'Notifications',
      'Paramètres',
    ]);
    expect(menu('prothesiste')).toEqual([
      'Tableau de bord',
      'Laboratoire & prothèses',
      'Notifications',
      'Paramètres',
    ]);
  });

  it('shows who is signed in and signs out', () => {
    auth.username.set('patient-paul-henry');
    const page = afficher('patient');
    expect(page.querySelector('.topbar-profile')?.textContent).toContain('Paul Henry');
    expect(page.querySelector('.topbar-profile')?.textContent).toContain('Patient');

    const deconnecter = vi.spyOn(auth, 'logout').mockImplementation(() => undefined);
    page.querySelector<HTMLButtonElement>('.logout')!.click();
    expect(deconnecter).toHaveBeenCalledOnce();
  });
});
