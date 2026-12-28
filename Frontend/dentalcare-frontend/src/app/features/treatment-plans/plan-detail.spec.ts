import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { LOCALE_ID } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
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
      { id: 5, acteId: null, etapePlanId: 70, acteCode: 'DEVITALISATION', statut: 'PRIS_EN_CHARGE', renforce: false },
    ]);
    await stable();
  }

  beforeEach(() => {
    registerLocaleData(localeFr);
    TestBed.configureTestingModule({
      imports: [PlanDetail],
      providers: [
        provideRouter([]),
        { provide: LOCALE_ID, useValue: 'fr' },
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

  it('un plan terminé n’a plus aucune action', async () => {
    await afficher('TERMINE', 'REALISEE');
    expect(bouton('Supprimer')).toBeUndefined();
    expect(bouton('Marquer réalisée')).toBeUndefined();
    expect(bouton('Débloquer')).toBeUndefined();
    expect(bouton('Abandonner')).toBeUndefined();
  });

  it('l’arcade et les étapes montrent la même dent', async () => {
    http.expectOne((r) => r.url.endsWith('/api/plans/7')).flush({
      id: 7, patientId: 'patient-ahmed', statut: 'EN_COURS', etapes: [
        { id: 70, ordre: 1, acteCode: 'DEVIT', dent: 36, statut: 'REALISEE' },
        { id: 71, ordre: 2, acteCode: 'EXTRACTION', dent: 18, statut: 'PLANIFIEE' },
      ],
    });
    await stable();
    const choisi = () => page().querySelector('.groupe.choisi .dent')?.textContent?.trim();
    expect(choisi()).toBeUndefined();

    page().querySelector('#dent-18')!.dispatchEvent(new MouseEvent('click', { bubbles: true }));
    fixture.detectChanges();
    expect(choisi()).toBe('Dent 18');

    bouton('Dent 36')!.click();
    fixture.detectChanges();
    expect(choisi()).toBe('Dent 36');
    expect(page().querySelector('#dent-36')!.getAttribute('aria-pressed')).toBe('true');
  });

  it('plan proposé : l’équipe attend le patient, ou enregistre un accord donné à la clinique', async () => {
    await afficher('PROPOSE', 'PLANIFIEE');
    expect(page().textContent).toContain('En attente de la réponse du patient');
    expect(bouton('Accepter le plan')).toBeUndefined();

    bouton('Accord donné à la clinique')!.click();
    const envoi = http.expectOne((r) => r.method === 'PATCH');
    expect(envoi.request.url).toMatch(/\/api\/plans\/7\/accepter$/);
    expect(envoi.request.body).toEqual({}); // le nom vient du token
    envoi.flush({
      id: 7, patientId: 'patient-ahmed', statut: 'ACCEPTE', etapes: [],
      devis: { id: 7, planId: 7, montantTotal: 180, accepteLe: '2026-12-28', acceptePar: 'dentiste', accord: 'CLINIQUE' },
    });
    await stable();
    expect(page().textContent).toMatch(/Accord donné à la clinique le 28 décembre 2026, enregistré par\s+dentiste/);
    expect(page().textContent).not.toContain('En attente de la réponse du patient');
  });

  it('réserver toutes les séances après l’accord : le refus de l’agenda ne retire pas l’accord', async () => {
    await afficher('ACCEPTE', 'PLANIFIEE');
    expect(bouton('Réserver toutes les séances')).toBeUndefined(); // rien à planifier pour l'instant
    http.expectOne((r) => r.url.endsWith('/api/rdv/a-planifier')).flush([
      { id: 1, planId: 7, patientId: 'patient-ahmed', acteCode: 'DEVIT', etapeId: 70 },
    ]);
    await stable();
    bouton('Réserver toutes les séances')!.click();
    const envoi = http.expectOne((r) => r.method === 'PATCH');
    expect(envoi.request.url).toMatch(/\/api\/plans\/7\/reserver-seances$/);
    envoi.flush({ id: 7, patientId: 'patient-ahmed', statut: 'ACCEPTE', etapes: [], motifRefusAgenda: 'Aucun créneau libre pour DEVIT' });
    await stable();
    expect(page().textContent).toContain('Séances non réservées : Aucun créneau libre pour DEVIT.');
    expect(page().textContent).toContain('Le plan reste accepté');
  });

  it('un brouillon peut être supprimé, par un admin seulement', async () => {
    await afficher('BROUILLON', 'PLANIFIEE');
    expect(bouton('Supprimer')).toBeUndefined();
    TestBed.inject(AuthService).roles.set(['admin', 'user']);
    fixture.detectChanges();
    expect(bouton('Supprimer')).toBeTruthy();
  });

  it('un assistant voit le plan, sans les actions de soin', async () => {
    TestBed.inject(AuthService).roles.set(['assistant']);
    await afficher('EN_COURS', 'PLANIFIEE');
    expect(bouton('Marquer réalisée')).toBeUndefined();
    expect(bouton('Clôturer')).toBeUndefined();
    expect(bouton('Abandonner')).toBeTruthy();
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

  it('un acte hors plan de même numéro qu’une étape n’apparaît pas dans les suivis du plan', async () => {
    http.expectOne((r) => r.url.endsWith('/api/plans/7')).flush({ id: 7, patientId: 'patient-ahmed', statut: 'EN_COURS', etapes: [{ id: 70, ordre: 1, acteCode: 'DEVIT', dent: 36, statut: 'REALISEE' }] });
    http.expectOne((r) => r.url.includes('/api/suivis/patient/')).flush([{ id: 6, acteId: 70, etapePlanId: null, acteCode: 'EXTRACTION', statut: 'ACTIF', renforce: false }]);
    await stable();
    expect(page().textContent).toContain('Aucun suivi ouvert pour ce plan.');
  });

  it('une étape en attente de cicatrisation se débloque au lieu de se réaliser', async () => {
    http.expectOne((r) => r.url.endsWith('/api/plans/7')).flush({
      id: 7, patientId: 'patient-ahmed', statut: 'EN_COURS', etapes: [
        { id: 70, ordre: 1, acteCode: 'DEVIT', dent: 36, statut: 'REALISEE', bloqueeJusquau: null },
        { id: 71, ordre: 2, acteCode: 'POSE_COURONNE', dent: 36, statut: 'EN_ATTENTE_CICATRISATION', bloqueeJusquau: '2027-01-02' },
      ],
    });
    await stable();
    expect(page().textContent).toContain('jusqu’au 2 janvier 2027');
    expect(bouton('Marquer réalisée')).toBeUndefined();
    bouton('Débloquer')!.click();
    const requete = http.expectOne((r) => r.url.endsWith('/api/plans/7/etapes/71/debloquer'));
    expect(requete.request.method).toBe('PATCH');
    // Le service renvoie l'étape seule, pas le plan
    requete.flush({ id: 71, ordre: 2, acteCode: 'POSE_COURONNE', dent: 36, statut: 'PLANIFIEE', bloqueeJusquau: null });
    http.expectOne((r) => r.url.endsWith('/api/plans/7')).flush({
      id: 7, patientId: 'patient-ahmed', statut: 'EN_COURS', etapes: [
        { id: 71, ordre: 2, acteCode: 'POSE_COURONNE', dent: 36, statut: 'PLANIFIEE', bloqueeJusquau: null },
      ],
    });
    await stable();
    expect(page().textContent).toContain('Étape 2 débloquée.');
    expect(bouton('Marquer réalisée')).toBeTruthy();
  });

  it('affiche pourquoi le laboratoire a refusé, et permet un nouvel accord', async () => {
    http.expectOne((r) => r.url.endsWith('/api/plans/7')).flush({
      id: 7, patientId: 'patient-ahmed', statut: 'PROPOSE', motifRefusLabo: 'Aucun laboratoire n\'accepte de commande', etapes: [],
    });
    await stable();
    expect(page().querySelector('[role=alert]')?.textContent).toContain('Aucun laboratoire n\'accepte de commande');
    expect(bouton('Accord donné à la clinique')).toBeTruthy();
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

  const deuxDetartrages = (statut: string) => ({
    id: 7, patientId: 'patient-ahmed', statut, etapes: [
      { id: 70, ordre: 1, acteCode: 'DETARTRAGE', dent: null, statut: 'REALISEE' },
      { id: 71, ordre: 2, acteCode: 'DETARTRAGE', dent: null, statut: 'PLANIFIEE' },
    ],
  });
  const aPlanifier = [70, 71].map((etapeId) => ({
    id: etapeId, planId: 7, patientId: 'patient-ahmed', acteCode: 'DETARTRAGE', recuLe: '2026-12-26T10:00:00', etapeId,
  }));
  const reserver = () => Array.from(page().querySelectorAll('button')).filter((b) => b.textContent?.trim() === 'Prendre rendez-vous');

  it('ne propose un rendez-vous que pour l’étape qui reste à faire', async () => {
    http.expectOne((r) => r.url.endsWith('/api/plans/7')).flush(deuxDetartrages('EN_COURS'));
    http.expectOne((r) => r.url.endsWith('/api/rdv/a-planifier')).flush(aPlanifier);
    await stable();
    expect(reserver().length).toBe(1);
  });

  it('plan abandonné : aucun rendez-vous à prendre, et un rappel pour celui qui est déjà pris', async () => {
    http.expectOne((r) => r.url.endsWith('/api/plans/7')).flush(deuxDetartrages('ABANDONNE'));
    http.expectOne((r) => r.url.endsWith('/api/rdv/a-planifier')).flush(aPlanifier);
    const rdv = (id: number, etapePlanId: number | null, statut: string, debut: string) => ({ id, etapePlanId, statut, debut, acteCode: 'DETARTRAGE' });
    http.expectOne((r) => r.url.includes('/api/rdv?patientId=')).flush([
      rdv(1, 71, 'CONFIRME', '2026-12-28T09:00:00'),
      rdv(2, 71, 'ANNULE', '2026-12-29T09:00:00'),
      rdv(3, 99, 'CONFIRME', '2026-12-30T09:00:00'),
      rdv(4, null, 'CONFIRME', '2026-12-31T09:00:00'),
    ]);
    await stable();
    expect(reserver().length).toBe(0);
    expect(page().textContent).toContain('pensez à annuler le rendez-vous du 28 décembre 2026 à 09:00');
    expect(page().textContent?.match(/pensez à annuler/g)?.length).toBe(1);
  });
});
