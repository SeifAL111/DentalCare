import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { AuthService } from './core/auth/auth.service';

describe('App', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([])],
    }).compileComponents();
  });

  it('should create the app', () => {
    const fixture = TestBed.createComponent(App);
    expect(fixture.componentInstance).toBeTruthy();
  });

  it('affiche un message et « Réessayer » quand Keycloak est injoignable', () => {
    TestBed.inject(AuthService).unreachable.set(true);
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const page = fixture.nativeElement as HTMLElement;
    expect(page.textContent).toContain('Connexion à Keycloak impossible');
    expect(page.querySelector('main button')?.textContent?.trim()).toBe('Réessayer');
    expect(page.querySelector('nav')).toBeNull();
  });
});
