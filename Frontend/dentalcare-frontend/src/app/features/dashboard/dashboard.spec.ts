import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { LOCALE_ID } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { API_GATEWAY_URL } from '../../core/services/api-config';
import { Dashboard } from './dashboard';

describe('Dashboard', () => {
  let fixture: ComponentFixture<Dashboard>;
  let http: HttpTestingController;
  const page = () => fixture.nativeElement as HTMLElement;
  const repondre = (debut: string, corps: object) =>
    http.expectOne((r) => r.urlWithParams.startsWith(debut)).flush(corps);
  const cartes = () =>
    [...page().querySelectorAll('.stat-card')].map((carte) =>
      [...carte.querySelectorAll('.muted, .stat-value')]
        .slice(0, 2)
        .map((e) => e.textContent)
        .join(' : '),
    );

  function afficher(role: string, username = 'compte') {
    registerLocaleData(localeFr);
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: LOCALE_ID, useValue: 'fr' },
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_GATEWAY_URL, useValue: '' },
      ],
    });
    TestBed.inject(AuthService).roles.set([role]);
    TestBed.inject(AuthService).username.set(username);
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Dashboard);
    fixture.detectChanges();
  }

  it('counts the open work, even when one service is stopped', async () => {
    afficher('dentiste');
    repondre('/api/dossiers', { contenu: [{ id: 1, patientId: 'patient-ahmed' }] });
    repondre('/api/rdv?date=', []);
    repondre('/api/plans', []);
    repondre('/api/suivis/alertes', [{ id: 1, patientId: 'patient-ahmed', acteCode: 'DEVIT' }]);
    repondre('/api/propositions', []);
    repondre('/api/audit', []);
    http
      .expectOne('/api/protheses/en-retard')
      .flush(null, { status: 503, statusText: 'Unavailable' });
    await fixture.whenStable();

    expect(cartes()).toEqual([
      'Dossiers patients : 1',
      'Rendez-vous du jour : 0',
      'Plans en cours : 0',
      'Prothèses en retard : —',
      'Alertes post-opératoires : 1',
    ]);
    expect(page().querySelector('[role=alert]')?.textContent).toContain('Laboratoire indisponible');
  });

  it('reads only the bookings and the plans of the patient who is signed in', async () => {
    afficher('patient', 'patient-paul-henry');
    const rdv = (id: number, fin: string, statut = 'CONFIRME') => ({
      ...{ id, fin, statut, debut: fin, acteCode: 'DETARTRAGE' },
      ...{ patientId: 'patient-paul-henry', praticienId: 'PRAT-001' },
    });
    repondre('/api/rdv?patientId=patient-paul-henry', [
      rdv(1, '2020-01-02T10:00:00'),
      rdv(2, '2999-01-02T10:00:00'),
      rdv(3, '2999-01-03T10:00:00', 'ANNULE'),
    ]);
    repondre('/api/plans?patientId=patient-paul-henry', []);
    http.verify(); // anything else would answer 403
    await fixture.whenStable();

    expect(cartes()).toEqual(['Mes prochains rendez-vous : 1', 'Plans en cours : 0']);
    expect(page().textContent).not.toContain('Nouveau rendez-vous');
  });
});
