import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Type } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { AuthService } from '../core/auth/auth.service';
import { ActeDialog } from './odontogram/acte-dialog';
import { CommandeDialog } from './laboratory/commande-dialog';
import { MessageDialog } from './coordination/message-dialog';
import { NoteDialog } from './coordination/note-dialog';
import { ReponseDialog } from './follow-up/reponse-dialog';
import { VerificationDialog } from './follow-up/verification-dialog';

describe('Formulaires des événements', () => {
  let fixture: ComponentFixture<unknown>;
  let http: HttpTestingController;
  let fermeAvec: string | undefined;

  const page = () => fixture.nativeElement as HTMLElement;
  const options = (nom: string) => Array.from(page().querySelectorAll(`[formControlName=${nom}] option`)).map((o) => o.textContent?.trim());

  async function stable() {
    await fixture.whenStable();
    fixture.detectChanges();
  }

  async function ouvrir(dialogue: Type<unknown>, data: unknown = {}) {
    fermeAvec = undefined;
    TestBed.configureTestingModule({
      imports: [dialogue],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: MAT_DIALOG_DATA, useValue: data },
        { provide: MatDialogRef, useValue: { close: (v: string) => (fermeAvec = v) } },
      ],
    });
    TestBed.inject(AuthService).username.set('ahmed');
    fixture = TestBed.createComponent(dialogue);
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  }

  async function repondre(fin: string, reponse: unknown) {
    http.expectOne((r) => r.url.endsWith(fin)).flush(reponse as object);
    await stable();
  }

  async function saisir(nom: string, valeur: string) {
    const champ = page().querySelector<HTMLInputElement | HTMLSelectElement>(`[formControlName=${nom}]`)!;
    if (champ instanceof HTMLSelectElement) {
      champ.selectedIndex = Array.from(champ.options).findIndex((o) => o.textContent!.includes(valeur));
    } else {
      champ.value = valeur;
    }
    champ.dispatchEvent(new Event(champ instanceof HTMLSelectElement ? 'change' : 'input'));
    await stable();
  }

  async function valider() {
    const form = page().querySelector('form')!;
    form.dispatchEvent(new Event('submit'));
    form.dispatchEvent(new Event('submit')); // double-clic
    await stable();
  }

  const dossiers = { contenu: [{ patientId: 'patient-ahmed' }] };
  const etape = (id: number, ordre: number, acteCode: string, statut = 'PLANIFIEE') => ({ id, ordre, acteCode, dent: 46, statut });
  const plans = [
    { id: 16, statut: 'EN_COURS', etapes: [etape(24, 1, 'DETARTRAGE', 'REALISEE'), etape(25, 2, 'DEVIT'), etape(26, 3, 'POSE_COURONNE')] },
    { id: 17, statut: 'PROPOSE', etapes: [etape(27, 1, 'EXTRACTION')] },
  ];

  it('acte : la prochaine étape du plan remplit la dent et l’acte', async () => {
    await ouvrir(ActeDialog);
    await repondre('/api/dossiers', dossiers);
    await saisir('patientId', 'Ahmed');
    await repondre('/api/plans?patientId=patient-ahmed', plans);
    expect(options('etapeId')).toEqual(['Aucune (acte hors plan)', 'Plan 16 · étape 2 · Dévitalisation · dent 46']);

    await saisir('etapeId', 'Plan 16');
    await valider();
    const requete = http.expectOne((r) => r.method === 'POST' && r.url.endsWith('/api/actes'));
    expect(requete.request.body).toEqual({ patientId: 'patient-ahmed', dentisteId: 'ahmed', dent: 46, typeActe: 'DEVITALISATION', etapePlanId: 25 });
    requete.flush({ id: 9 });
    expect(fermeAvec).toContain('Acte n° 9 enregistré');
  });

  it('acte : la dent se choisit aussi sur l’arcade', async () => {
    await ouvrir(ActeDialog);
    page().querySelector('#dent-37')!.dispatchEvent(new MouseEvent('click', { bubbles: true }));
    await stable();
    expect(page().querySelector<HTMLInputElement>('[formControlName=dent]')!.value).toBe('37');
    await saisir('dent', '46');
    expect(page().querySelector('#dent-46')!.getAttribute('aria-pressed')).toBe('true');
  });

  it('acte : un refus (409) est expliqué et le formulaire reste ouvert', async () => {
    await ouvrir(ActeDialog);
    await repondre('/api/dossiers', dossiers);
    await saisir('patientId', 'Ahmed');
    await repondre('/api/plans?patientId=patient-ahmed', []);
    await saisir('typeActe', 'Extraction');
    await saisir('dent', '99');
    await valider();
    http.expectNone((r) => r.method === 'POST');

    await saisir('dent', '36');
    await valider();
    http.expectOne((r) => r.method === 'POST').flush({ message: 'Consentement signé obligatoire' }, { status: 409, statusText: 'Conflict' });
    await stable();
    expect(page().querySelector('[role=alert]')?.textContent).toContain('Consentement signé obligatoire');
    expect(fermeAvec).toBeUndefined();
  });

  it('réponse : dit si une alerte est levée', async () => {
    await ouvrir(ReponseDialog, { id: 7, protocoleId: 1, patientId: 'patient-ahmed', acteCode: 'DEVITALISATION' });
    await repondre('/api/protocoles/1', { jours: [1, 3], questions: [{ id: 1, libelle: 'Douleur de 0 à 10 ?', seuilAlerte: 7 }] });
    expect(options('jour')).toEqual(['J+1', 'J+3']);
    await saisir('jour', 'J+3');
    await saisir('valeur', '11');
    await valider();
    http.expectNone((r) => r.method === 'POST');

    await saisir('valeur', '9');
    await valider();
    const requete = http.expectOne((r) => r.url.endsWith('/api/suivis/7/reponses'));
    expect(requete.request.body).toEqual({ jour: 3, questionId: 1, valeur: 9 });
    requete.flush({ alerteCreee: true, motifAlerte: 'Douleur 9 à J+3 (seuil 7)' });
    expect(fermeAvec).toContain('Alerte levée : Douleur 9 à J+3 (seuil 7)');
  });

  it('vérification : ne concerne que le suivi choisi, à la date simulée', async () => {
    await ouvrir(VerificationDialog, { id: 7, patientId: 'patient-ahmed', acteCode: 'DEVITALISATION' });
    await saisir('date', '2026-12-30');
    await valider();
    http.expectOne((r) => r.url.endsWith('/api/suivis/verifier-reponses?suiviId=7&date=2026-12-30')).flush([{ id: 7 }]);
    expect(fermeAvec).toContain('Patient sans réponse');
  });

  it('commande : date passée acceptée, liée à la couronne du plan', async () => {
    await ouvrir(CommandeDialog);
    await repondre('/api/dossiers', dossiers);
    await repondre('/api/laboratoires', [
      { id: 1, nom: 'Labo Sfax', statut: 'EN_SERVICE' },
      { id: 2, nom: 'Labo Tunis', statut: 'SUSPENDU' },
    ]);
    expect(options('laboratoireId')).toEqual(['Labo Sfax']);
    await saisir('patientId', 'Ahmed');
    await repondre('/api/plans?patientId=patient-ahmed', plans);
    await saisir('etapeId', 'Plan 16 · étape 3');
    await saisir('datePromesse', '2026-12-25');
    await valider();
    const requete = http.expectOne((r) => r.method === 'POST' && r.url.endsWith('/api/protheses?laboratoireId=1'));
    expect(requete.request.body).toEqual({
      patientId: 'patient-ahmed', planId: 16, etapePlanId: 26, dent: 46, typeProthese: 'Couronne dent 46', datePromesse: '2026-12-25',
    });
    requete.flush({ id: 8 });
    expect(fermeAvec).toContain('Commande n° 8 créée');
  });

  it('message d’un patient : envoyé une seule fois, sans rien changer dans l’agenda', async () => {
    await ouvrir(MessageDialog);
    await repondre('/api/dossiers', dossiers);
    await valider();
    http.expectNone((r) => r.method === 'POST'); // formulaire vide
    await saisir('patientId', 'Ahmed');
    const texte = page().querySelector<HTMLTextAreaElement>('textarea')!;
    texte.value = 'Un autre jour svp';
    texte.dispatchEvent(new Event('input'));
    await valider();
    const envoi = http.expectOne((r) => r.method === 'POST');
    expect(envoi.request.url).toMatch(/\/api\/assistant\/messages$/);
    expect(envoi.request.body).toEqual({ patientId: 'patient-ahmed', contenu: 'Un autre jour svp' });
    envoi.flush(null);
    expect(fermeAvec).toContain('Actualiser');
  });

  it('note du dentiste : une note non comprise reste dans le formulaire', async () => {
    await ouvrir(NoteDialog);
    await repondre('/api/dossiers', dossiers);
    await saisir('patientId', 'Ahmed');
    const texte = page().querySelector<HTMLTextAreaElement>('textarea')!;
    texte.value = 'Voir avec le patient';
    texte.dispatchEvent(new Event('input'));
    await valider();
    const envoi = http.expectOne((r) => r.method === 'POST');
    expect(envoi.request.url).toMatch(/\/api\/assistant\/plans$/);
    expect(envoi.request.body).toEqual({ patientId: 'patient-ahmed', note: 'Voir avec le patient' });
    envoi.flush({ detail: 'L’agent n’a pas compris la note' }, { status: 422, statusText: 'Unprocessable' });
    await stable();
    expect(page().textContent).toContain('pas compris la note');
    expect(texte.value).toBe('Voir avec le patient');
    expect(fermeAvec).toBeUndefined();
  });
});
