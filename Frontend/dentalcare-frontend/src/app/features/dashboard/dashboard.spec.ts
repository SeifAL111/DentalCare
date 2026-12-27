import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { LOCALE_ID } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Dashboard } from './dashboard';

describe('Dashboard', () => {
  let fixture: ComponentFixture<Dashboard>;
  let http: HttpTestingController;
  const page = () => fixture.nativeElement as HTMLElement;
  const repondre = (fin: string, corps: object) => http.expectOne((r) => r.url.endsWith(fin)).flush(corps);
  const etape = (acteCode: string, dent: number, statut = 'PLANIFIEE') => ({ id: dent, ordre: 1, acteCode, dent, statut });

  async function stable() {
    await fixture.whenStable();
    fixture.detectChanges();
  }

  beforeEach(() => {
    registerLocaleData(localeFr);
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: LOCALE_ID, useValue: 'fr' }, provideHttpClient(), provideHttpClientTesting()],
    });
    fixture = TestBed.createComponent(Dashboard);
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  it('compte ce qui est à traiter, même si un service est arrêté', async () => {
    repondre('/api/rdv/a-planifier', [{}, {}]);
    repondre('/api/propositions', [{ statut: 'EN_ATTENTE' }, { statut: 'APPROUVEE' }]);
    repondre('/api/suivis/alertes', []);
    http.expectOne((r) => r.url.endsWith('/api/protheses/en-retard')).flush(null, { status: 503, statusText: 'Arrêté' });
    await stable();
    const lignes = Array.from(page().querySelectorAll('.attention a')).map((a) =>
      Array.from(a.children).map((e) => e.textContent).join(' '),
    );
    expect(lignes).toEqual(['2 Actes à planifier', '1 Propositions en attente', '– Commandes en retard Service indisponible', '0 Suivis en alerte']);
  });

  it('montre la bouche du premier patient, puis celle du patient choisi', async () => {
    repondre('/api/plans', [
      { id: 1, patientId: 'patient-paul-henry', statut: 'EN_COURS', etapes: [etape('DEVIT', 37)] },
      { id: 2, patientId: 'patient-ahmed', statut: 'ACCEPTE', etapes: [etape('EXTRACTION', 45)] },
      { id: 3, patientId: 'patient-julien-roux', statut: 'TERMINE', etapes: [etape('DEVIT', 11, 'REALISEE')] },
    ]);
    await stable();
    const patients = Array.from(page().querySelectorAll<HTMLButtonElement>('.patients button'));
    expect(patients.map((b) => b.querySelector('strong')?.textContent)).toEqual(['Ahmed', 'Paul Henry']);
    expect(page().querySelector('#dent-45')?.getAttribute('aria-label')).toBe('Dent 45, extraction, planifiée');
    http.expectOne((r) => r.url.endsWith('/api/odontogrammes/patient-ahmed'));

    patients[1].click();
    await stable();
    http.expectOne((r) => r.url.endsWith('/api/odontogrammes/patient-paul-henry'));
    expect(page().querySelector('#dent-37')?.getAttribute('aria-label')).toBe('Dent 37, dévitalisation, planifiée');
    expect(page().querySelector('#dent-45')?.getAttribute('aria-label')).toBe('Dent 45, saine');
  });
});
