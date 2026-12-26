import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { PlanList } from './plan-list';

describe('PlanList', () => {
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
