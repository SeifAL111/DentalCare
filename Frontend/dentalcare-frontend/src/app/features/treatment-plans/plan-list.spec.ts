import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { PlanList } from './plan-list';

describe('PlanList', () => {
  async function ouvrir() {
    registerLocaleData(localeFr);
    TestBed.configureTestingModule({
      imports: [PlanList],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(PlanList);
    fixture.componentRef.setInput('nouveau', '1');
    fixture.detectChanges();
    return fixture;
  }

  it('la dent choisie sur l’arcade et le champ « Dent » restent identiques', async () => {
    const fixture = await ouvrir();
    const page = fixture.nativeElement as HTMLElement;
    const champs = () => page.querySelectorAll<HTMLInputElement>('input[formControlName=dent]');
    const dent = (numero: number) => page.querySelector(`#dent-${numero}`)!;

    dent(36).dispatchEvent(new MouseEvent('click', { bubbles: true }));
    fixture.detectChanges();
    expect(champs()[0].value).toBe('36');

    // Une nouvelle étape reçoit la dent suivante, sans changer la première
    fixture.componentInstance['addEtape']();
    fixture.detectChanges();
    dent(16).dispatchEvent(new MouseEvent('click', { bubbles: true }));
    fixture.detectChanges();
    expect([champs()[0].value, champs()[1].value]).toEqual(['36', '16']);

    champs()[1].value = '18';
    champs()[1].dispatchEvent(new Event('input'));
    fixture.detectChanges();
    expect(dent(18).getAttribute('aria-pressed')).toBe('true');
    expect(dent(16).getAttribute('aria-pressed')).toBe('false');
  });

  it('affiche le plan le plus récent en premier', async () => {
    const fixture = await ouvrir();
    TestBed.inject(HttpTestingController)
      .expectOne((r) => r.url.endsWith('/api/plans'))
      .flush([3, 19, 5].map((id) => ({ id, patientId: 'patient-ahmed', statut: 'BROUILLON', etapes: [], creeLe: '2026-12-26T10:00:00' })));
    fixture.detectChanges();
    const liens = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('tbody a')).map((a) => a.textContent);
    expect(liens).toEqual(['Plan n° 19', 'Plan n° 5', 'Plan n° 3']);
  });

  it('un double-clic sur « Créer le plan » ne crée qu’un seul plan', () => {
    registerLocaleData(localeFr);
    TestBed.configureTestingModule({
      imports: [PlanList],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(PlanList);
    fixture.componentRef.setInput('nouveau', '1');
    fixture.detectChanges();
    fixture.componentInstance['form'].setValue({ patientId: 'patient-ahmed', etapes: [{ acteCode: 'DEVIT', dent: '36' }] });
    const creer = (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('button[type=submit]')!;
    creer.click();
    creer.click();
    TestBed.inject(HttpTestingController).expectOne((r) => r.method === 'POST' && r.url.endsWith('/api/plans'));
  });
});
