import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA } from '@angular/material/dialog';
import { RecordDialog } from './record-dialog';

describe('RecordDialog', () => {
  it('affiche allergies, antécédents et consentements du dossier', async () => {
    registerLocaleData(localeFr);
    TestBed.configureTestingModule({
      imports: [RecordDialog],
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: MAT_DIALOG_DATA, useValue: 1 }],
    });
    const fixture = TestBed.createComponent(RecordDialog);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController)
      .expectOne((r) => r.url.endsWith('/api/dossiers/1'))
      .flush({
        id: 1, patientId: 'patient-ahmed', groupeSanguin: 'O+', statutAllergies: 'RENSEIGNEES',
        allergies: [{ id: 1, substance: 'Pénicilline', severite: 'ANAPHYLAXIE', reaction: 'Œdème' }],
        antecedents: [],
        consentements: [{ id: 1, typeActe: 'EXTRACTION', statut: 'SIGNE', signeLe: '2026-12-26T13:29:25', expireLe: '2027-12-26' }],
      });
    await fixture.whenStable();
    fixture.detectChanges();
    const texte = (fixture.nativeElement as HTMLElement).textContent;
    expect(texte).toContain('Dossier de Ahmed');
    expect(texte).toContain('Pénicilline');
    expect(texte).toContain('Anaphylaxie');
    expect(texte).toContain('Aucun antécédent');
    expect(texte).toContain('Extraction');
    expect(texte).toContain('26 déc. 2027');
  });
});
