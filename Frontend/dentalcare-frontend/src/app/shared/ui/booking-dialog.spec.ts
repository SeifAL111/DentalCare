import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { BookingDialog } from './booking-dialog';

describe('BookingDialog', () => {
  let fixture: ComponentFixture<BookingDialog>;
  let http: HttpTestingController;
  let fermeAvec: unknown;

  const creneau = (debut: string, praticienId = 'PRAT-001') => ({ debut, praticienId, fauteuilId: 1, fauteuilNumero: 'F1' });
  const lundi9h = creneau('2026-12-28T09:00:00');
  const lundi10h = creneau('2026-12-28T10:00:00', 'PRAT-002');
  const mardi9h = creneau('2026-12-29T09:15:00');

  const texte = () => (fixture.nativeElement as HTMLElement).textContent ?? '';
  const bouton = (label: string) =>
    Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('button')).find((b) => b.textContent?.trim() === label);

  async function repondreCreneaux(reponse: unknown, status = 200) {
    const requete = http.expectOne((r) => r.url.includes('/api/creneaux'));
    requete.flush(reponse as object, { status, statusText: 'x' });
    await fixture.whenStable();
    fixture.detectChanges();
    return requete.request.urlWithParams;
  }

  beforeEach(() => {
    registerLocaleData(localeFr);
    fermeAvec = undefined;
    TestBed.configureTestingModule({
      imports: [BookingDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: MAT_DIALOG_DATA, useValue: { patientId: 'patient-ahmed', acteCode: 'DETARTRAGE', etapePlanId: 71 } },
        { provide: MatDialogRef, useValue: { close: (v: unknown) => (fermeAvec = v) } },
      ],
    });
    fixture = TestBed.createComponent(BookingDialog);
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  async function choisirEtReserver() {
    bouton('09:00')!.click();
    fixture.detectChanges();
    bouton('Réserver')!.click();
    fixture.detectChanges();
    return http.expectOne((r) => r.method === 'POST' && r.url.endsWith('/api/rdv'));
  }

  it('propose les créneaux du premier jour libre', async () => {
    expect(await repondreCreneaux([lundi9h, lundi10h, mardi9h])).toContain('acte=DETARTRAGE');
    expect(texte()).toContain('lundi 28 décembre');
    expect(bouton('09:00')).toBeTruthy();
    expect(bouton('10:00')).toBeTruthy();
    expect(bouton('09:15')).toBeUndefined();
    expect(bouton('Réserver')!.disabled).toBe(true);
  });

  it('réserve le créneau choisi puis se ferme avec un message', async () => {
    await repondreCreneaux([lundi9h, lundi10h]);
    const requete = await choisirEtReserver();
    expect(requete.request.body).toEqual({
      patientId: 'patient-ahmed', acteCode: 'DETARTRAGE', praticienId: 'PRAT-001', fauteuilId: 1, debut: '2026-12-28T09:00:00',
      etapePlanId: 71,
    });
    requete.flush({ id: 1 });
    expect(fermeAvec).toBe('Rendez-vous réservé : Détartrage, lundi 28 décembre à 09:00.');
  });

  it('un double-clic ne réserve qu’une fois', async () => {
    await repondreCreneaux([lundi9h]);
    bouton('09:00')!.click();
    fixture.detectChanges();
    const reserver = bouton('Réserver')!;
    reserver.click();
    reserver.click();
    http.expectOne((r) => r.method === 'POST');
  });

  it('le dit quand aucun créneau n’est libre', async () => {
    await repondreCreneaux([]);
    expect(texte()).toContain('Aucun créneau libre');
  });

  it('créneau déjà pris (409) : l’explique et recharge les créneaux', async () => {
    await repondreCreneaux([lundi9h, lundi10h]);
    (await choisirEtReserver()).flush({ message: 'Le fauteuil F1 est déjà pris sur ce créneau' }, { status: 409, statusText: 'Conflict' });
    await repondreCreneaux([lundi10h]);
    expect(texte()).toContain('Le fauteuil F1 est déjà pris sur ce créneau. Choisissez un autre créneau.');
    expect(bouton('09:00')).toBeUndefined();
    expect(fermeAvec).toBeUndefined();
  });

  it('agenda arrêté : message lisible', async () => {
    await repondreCreneaux({}, 503);
    expect(texte()).toContain('L’agenda est indisponible pour le moment');
    expect(texte()).not.toContain('Aucun créneau libre');
  });
});
