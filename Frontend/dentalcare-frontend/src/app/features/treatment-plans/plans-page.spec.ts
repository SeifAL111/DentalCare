import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MATERIAL_ANIMATIONS } from '@angular/material/core';
import { provideRouter } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { API_GATEWAY_URL } from '../../core/services/api-config';
import { Plan } from '../../shared/models/plan';
import { PlansPage } from './plans-page';

const PLAN: Plan = {
  id: 7,
  patientId: 'patient-camille-dubois',
  statut: 'EN_COURS',
  creeLe: '2026-12-01T09:00:00',
  misAJourLe: '2026-12-01T09:00:00',
  etapes: [
    { id: 1, ordre: 1, acteCode: 'DEVIT', dent: 36, statut: 'REALISEE', bloqueeJusquau: null },
    {
      id: 2,
      ordre: 2,
      acteCode: 'POSE_COURONNE',
      dent: 36,
      statut: 'PLANIFIEE',
      bloqueeJusquau: null,
    },
  ],
  devis: {
    id: 7,
    planId: 7,
    montantTotal: 530,
    accepteLe: '2026-12-02',
    acceptePar: 'patient-paul-henry',
    accord: 'PATIENT',
  },
  motifRefusLabo: null,
  motifRefusAgenda: null,
};

describe('PlansPage', () => {
  let fixture: ComponentFixture<PlansPage>;
  let http: HttpTestingController;
  const page = () => fixture.nativeElement as HTMLElement;
  const bouton = (texte: string) =>
    [...document.querySelectorAll<HTMLElement>('button')].find((b) =>
      b.textContent?.includes(texte),
    );

  function afficher(role: string, username = 'compte') {
    TestBed.configureTestingModule({
      imports: [PlansPage],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_GATEWAY_URL, useValue: '' },
        { provide: MATERIAL_ANIMATIONS, useValue: { animationsDisabled: true } },
      ],
    });
    const auth = TestBed.inject(AuthService);
    auth.roles.set([role]);
    auth.username.set(username);
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(PlansPage);
    fixture.detectChanges();
  }

  /** Lists used by the creation form; the page is not stable until they have answered. */
  function listesDuFormulaire() {
    http.expectOne('/api/actes-catalogue').flush([]);
    http
      .expectOne((req) => req.url === '/api/dossiers')
      .flush({ contenu: [{ id: 1, patientId: 'patient-ahmed' }] });
  }

  it('shows the plans returned by the service', async () => {
    afficher('dentiste');
    listesDuFormulaire();
    http.expectOne('/api/plans').flush([PLAN]);
    await fixture.whenStable();

    expect(page().textContent).toContain('Camille Dubois');
    expect(page().textContent).toContain('50 %');
    expect(page().textContent).toContain('530,000 DT');
    expect(page().querySelector('a[href="/plans/7"]')).toBeTruthy();
  });

  it('explains when the service is down', async () => {
    afficher('dentiste');
    listesDuFormulaire();
    http.expectOne('/api/plans').flush(null, { status: 503, statusText: 'Unavailable' });
    await fixture.whenStable();

    expect(page().querySelector('[role=alert]')?.textContent).toContain(
      'Plan de Traitement indisponible',
    );
  });

  it('asks a patient only for what the services allow: their own plans', async () => {
    afficher('patient', 'patient-paul-henry');
    http.expectOne('/api/plans?patientId=patient-paul-henry').flush([PLAN]);
    http.verify(); // no catalogue and no medical records: both would answer 403
    await fixture.whenStable();

    expect(page().textContent).not.toContain('Nouveau plan');
    expect(page().querySelector('a[href="/plans/7"]')).toBeNull();
    bouton('Voir le plan')!.click();
    await fixture.whenStable();
    http.verify();
    const texte = document.querySelector('mat-dialog-container')?.textContent;
    expect(texte).toContain('Pose de couronne');
    expect(texte).toContain('Accepté par le patient le');
    expect(bouton('Accepter le devis')).toBeUndefined(); // already accepted
  });

  it('lets a patient accept their own quote, after a confirmation', async () => {
    const propose: Plan = {
      ...PLAN,
      statut: 'PROPOSE',
      devis: { ...PLAN.devis!, accepteLe: null, acceptePar: null, accord: null },
    };
    afficher('patient', 'patient-paul-henry');
    http.expectOne('/api/plans?patientId=patient-paul-henry').flush([propose]);
    await fixture.whenStable();
    bouton('Voir le plan')!.click();
    await fixture.whenStable();

    bouton('Accepter le devis')!.click();
    await fixture.whenStable();
    http.verify(); // nothing is sent before the confirmation
    expect(document.body.textContent).toContain('530,000 DT. Après votre accord');
    bouton('Oui, j’accepte')!.click();
    await fixture.whenStable();

    const envoi = http.expectOne('/api/plans/7/accepter');
    expect(envoi.request.method).toBe('PATCH');
    expect(envoi.request.body).toEqual({});
    envoi.flush({ ...PLAN, statut: 'ACCEPTE' });
    await fixture.whenStable();
    expect(bouton('Accepter le devis')).toBeUndefined();
    expect(document.querySelector('mat-dialog-container')?.textContent).toContain(
      'Accepté par le patient',
    );
  });

  it('puts the tooth chosen on the arch in the step being filled in', async () => {
    afficher('dentiste');
    listesDuFormulaire();
    http.expectOne('/api/plans').flush([]);
    await fixture.whenStable();
    bouton('Nouveau plan')!.click();
    await fixture.whenStable();

    const champs = () =>
      [...document.querySelectorAll<HTMLSelectElement>('select[formControlName=dent]')].map(
        (champ) => champ.value,
      );
    const choisir = async (dent: number) => {
      document
        .querySelector(`#dent-${dent}`)!
        .dispatchEvent(new MouseEvent('click', { bubbles: true }));
      await fixture.whenStable();
    };
    await choisir(36);
    bouton('Ajouter une étape')!.click();
    await fixture.whenStable();
    await choisir(16);
    expect(champs()).toEqual(['36', '16']);
  });
});
