import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { PlanDetail } from './plan-detail';

describe('PlanDetail', () => {
  let fixture: ComponentFixture<PlanDetail>;
  let http: HttpTestingController;
  const page = () => fixture.nativeElement as HTMLElement;
  const bouton = (label: string) => Array.from(page().querySelectorAll('button')).find((b) => b.textContent?.trim() === label);

  async function stable() {
    await fixture.whenStable();
    fixture.detectChanges();
  }

  async function afficher(statut: string, etape: string) {
    http.expectOne((r) => r.url.endsWith('/api/plans/7')).flush({
      id: 7, patientId: 'patient-ahmed', statut, etapes: [{ id: 70, ordre: 1, acteCode: 'DEVIT', dent: 36, statut: etape }],
    });
    http.expectOne((r) => r.url.includes('/api/suivis/patient/')).flush([
      { id: 5, acteId: 70, acteCode: 'DEVITALISATION', statut: 'PRIS_EN_CHARGE', renforce: false },
    ]);
    await stable();
  }

  beforeEach(() => {
    registerLocaleData(localeFr);
    TestBed.configureTestingModule({
      imports: [PlanDetail],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: MatDialog, useValue: { open: () => ({ afterClosed: () => of(true) }) } },
      ],
    });
    fixture = TestBed.createComponent(PlanDetail);
    fixture.componentRef.setInput('id', '7');
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
  });

  it('n’affiche plus l’ancien plan quand le suivant est introuvable', async () => {
    await afficher('EN_COURS', 'PLANIFIEE');
    fixture.componentRef.setInput('id', '999');
    fixture.detectChanges();
    http.expectOne((r) => r.url.endsWith('/api/plans/999')).flush(null, { status: 404, statusText: 'Not Found' });
    await stable();
    expect(page().textContent).not.toContain('Plan n° 7');
    expect(page().textContent).toContain('introuvable');
  });

  it('un plan terminé n’a ni « Supprimer » ni colonne Action', async () => {
    await afficher('TERMINE', 'REALISEE');
    expect(bouton('Supprimer')).toBeUndefined();
    expect(Array.from(page().querySelectorAll('th')).map((th) => th.textContent)).not.toContain('Action');
  });

  it('un brouillon peut être supprimé', async () => {
    await afficher('BROUILLON', 'PLANIFIEE');
    expect(bouton('Supprimer')).toBeTruthy();
  });

  it('un double-clic ne réalise l’étape qu’une fois', async () => {
    await afficher('EN_COURS', 'PLANIFIEE');
    const realiser = bouton('Marquer réalisée')!;
    realiser.click();
    realiser.click();
    http.expectOne((r) => r.url.endsWith('/etapes/70/realiser'));
  });

  it('clôture un suivi pris en charge', async () => {
    await afficher('EN_COURS', 'REALISEE');
    bouton('Clôturer')!.click();
    expect(http.expectOne((r) => r.url.endsWith('/api/suivis/5/cloturer')).request.method).toBe('PATCH');
  });

  it('plan abandonné : les échéances non réglées sont annulées, les autres restent réglées', async () => {
    http.expectOne((r) => r.url.endsWith('/api/plans/7')).flush({ id: 7, patientId: 'patient-ahmed', statut: 'ABANDONNE', etapes: [] });
    http.expectOne((r) => r.url.endsWith('/api/plans/7/echeancier')).flush([
      { id: 1, montant: 60, dateLimite: '2027-01-02', reglee: true, statut: 'REGLEE' },
      { id: 2, montant: 60, dateLimite: '2027-01-25', reglee: false, statut: 'ANNULEE' },
    ]);
    await stable();
    const badges = Array.from(page().querySelectorAll('app-status')).map((b) => b.textContent?.trim());
    expect(badges).toEqual(['Abandonné', 'Réglée', 'Annulée']);
    expect(page().textContent).toContain('Plan abandonné : les échéances non réglées sont annulées.');
    expect(page().textContent?.toLowerCase()).not.toContain('à régler');
  });
});
