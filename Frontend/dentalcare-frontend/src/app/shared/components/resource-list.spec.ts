import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { describeHttpError } from '../../core/services/http-error';
import { SERVICE_PAGES } from '../models/service-pages';
import { ResourceList } from './resource-list';

describe('ResourceList', () => {
  /** Affiche la page « dossiers » avec la réponse donnée et renvoie le texte de chaque ligne. */
  async function lignes(reponse: unknown, key = 'dossiers', actions = false): Promise<string[][]> {
    TestBed.configureTestingModule({
      imports: [ResourceList],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(ResourceList);
    fixture.componentRef.setInput('key', key);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController)
      .expectOne((req) => req.url.endsWith(SERVICE_PAGES.find((p) => p.key === key)!.path))
      .flush(reponse as object);
    await fixture.whenStable();
    fixture.detectChanges();
    const rows = (fixture.nativeElement as HTMLElement).querySelectorAll('tbody tr');
    return Array.from(rows).map((tr) =>
      Array.from(tr.querySelectorAll(actions || key !== 'dossiers' ? 'td' : 'td[data-label]')).map((td) => td.textContent?.trim() ?? ''),
    );
  }

  const dossiers = [
    { id: 1, patientId: 'P-1' },
    { id: 2, patientId: 'P-2' },
  ];
  const attendu = [
    ['1', 'P-1'],
    ['2', 'P-2'],
  ];

  it('affiche une ligne par élément pour une liste simple', async () => {
    expect(await lignes(dossiers)).toEqual(attendu);
  });

  it('déplie la page de dossier-medical ({ contenu: [...] })', async () => {
    const page = { contenu: dossiers, page: 0, taille: 20, totalElements: 2, totalPages: 1 };
    expect(await lignes(page)).toEqual(attendu);
  });

  it('déplie une page Spring ({ content: [...] })', async () => {
    expect(await lignes({ content: dossiers, totalElements: 2 })).toEqual(attendu);
  });

  it('propose « Prendre rendez-vous » pour chaque acte à planifier', async () => {
    const actes = [{ id: 1, planId: 3, patientId: 'P-1', acteCode: 'DETARTRAGE' }];
    expect((await lignes(actes, 'a-planifier'))[0].at(-1)).toBe('Prendre rendez-vous');
  });

  describe('décision sur une proposition', () => {
    const propositions = [
      { id: 1, titre: 'A', statut: 'EN_ATTENTE' },
      { id: 2, titre: 'B', statut: 'APPROUVEE' },
    ];
    let question = '';
    let page: HTMLElement;
    let http: HttpTestingController;
    let fixture: ComponentFixture<ResourceList>;

    async function stable() {
      await fixture.whenStable();
      fixture.detectChanges();
    }

    async function ouvrir(confirme: boolean, recues: Record<string, unknown>[] = propositions) {
      TestBed.configureTestingModule({
        imports: [ResourceList],
        providers: [
          provideRouter([]),
          provideHttpClient(),
          provideHttpClientTesting(),
          { provide: MatDialog, useValue: { open: (_: unknown, o: { data: { text: string } }) => { question = o.data.text; return { afterClosed: () => of(confirme) }; } } },
        ],
      });
      TestBed.inject(AuthService).username.set('ahmed');
      fixture = TestBed.createComponent(ResourceList);
      fixture.componentRef.setInput('key', 'propositions');
      fixture.detectChanges();
      http = TestBed.inject(HttpTestingController);
      http.expectOne((r) => r.url.endsWith('/api/propositions')).flush(recues);
      await stable();
      page = fixture.nativeElement;
    }
    const boutons = () => Array.from(page.querySelectorAll<HTMLButtonElement>('tbody button'));

    it('n’est proposée que si elle est en attente', async () => {
      await ouvrir(true);
      expect(boutons().map((b) => b.textContent?.trim())).toEqual(['Approuver', 'Refuser']);
    });

    it('est envoyée une seule fois, sans nom : le service le lit dans le token', async () => {
      await ouvrir(true);
      boutons()[0].click();
      fixture.detectChanges();
      expect(boutons().every((b) => b.disabled)).toBe(true);
      const requete = http.expectOne((r) => r.method === 'PATCH');
      expect(requete.request.url).toMatch(/\/api\/propositions\/1\/approuver$/);
      requete.flush({});
      http.expectOne((r) => r.method === 'GET').flush([]);
      await stable();
      expect(page.textContent).toContain('Proposition approuvée.');
    });

    it('dit si elle vient de l’IA ou d’une règle, et rien pour une ancienne proposition', async () => {
      await ouvrir(true, [
        { id: 3, titre: 'C', statut: 'EN_ATTENTE', origine: 'IA', raison: 'Même moment de la journée.' },
        { id: 4, titre: 'D', statut: 'EN_ATTENTE', origine: 'REGLE', raison: null },
        { id: 5, titre: 'E', statut: 'EN_ATTENTE', origine: null, raison: null },
      ]);
      const origines = [...page.querySelectorAll('td[data-label="Choisi par"]')].map((td) => td.textContent?.trim());
      expect(origines).toEqual(['IA', 'Règle fixe', '–']);
      expect(page.textContent).toContain('Même moment de la journée.');
    });

    it('montre avant d’approuver le message que le patient va recevoir', async () => {
      await ouvrir(false, [{ id: 6, titre: 'F', statut: 'EN_ATTENTE', messagePatient: 'Votre rendez-vous est déplacé.' }]);
      boutons()[0].click();
      expect(question).toContain('Message pour le patient : « Votre rendez-vous est déplacé. »');
      boutons()[1].click();
      expect(question).not.toContain('Votre rendez-vous est déplacé.'); // refuser n'écrit rien au patient
    });

    it('n’est pas envoyée si l’utilisateur annule', async () => {
      await ouvrir(false);
      boutons()[1].click();
      http.expectNone((r) => r.method === 'PATCH');
    });

    it('affiche l’explication du service en cas de refus (409)', async () => {
      await ouvrir(true);
      boutons()[0].click();
      http.expectOne((r) => r.method === 'PATCH').flush({ erreur: 'La proposition 1 est déjà APPROUVEE' }, { status: 409, statusText: 'Conflict' });
      await stable();
      expect(page.textContent).toContain('La proposition 1 est déjà APPROUVEE');
      expect(boutons().length).toBe(2);
    });
  });

  it('explique pourquoi une approbation a échoué quand l’agenda est arrêté (503)', () => {
    const erreur = new HttpErrorResponse({ status: 503, error: { erreur: 'L\'agenda est indisponible' } });
    expect(describeHttpError(erreur)).toContain('L\'agenda est indisponible');
    expect(describeHttpError(new HttpErrorResponse({ status: 503 }))).toContain('Ce service est indisponible');
  });

  it('propose de prendre en charge ou de clôturer un suivi en alerte', async () => {
    const texte = (await lignes([{ id: 3, patientId: 'P-1', statut: 'EN_ALERTE' }], 'suivis-en-alerte'))[0].at(-1);
    expect(texte).toContain('Prendre en charge');
    expect(texte).toContain('Clôturer');
  });

  it('signale une urgence et une prothèse prête, et rien sinon', async () => {
    const rdv = [{ id: 1, urgence: true }, { id: 2, urgence: false }];
    expect((await lignes(rdv, 'rendez-vous')).map((l) => l[0])).toEqual(['Urgent', '–']);
    TestBed.resetTestingModule();
    const actes = [{ id: 1, planId: 3, prothesePreteLe: '2026-12-26T10:00:00' }, { id: 2, planId: 3, prothesePreteLe: null }];
    expect((await lignes(actes, 'a-planifier')).map((l) => l[1])).toEqual(['Prothèse prête', '–']);
  });

  it('propose la prochaine étape d’une commande et la suspension d’un laboratoire', async () => {
    const commandes = ['EN_ATTENTE', 'CONTROLE', 'ANNULEE'].map((statut, id) => ({ id, statut }));
    expect((await lignes(commandes, 'protheses')).map((l) => l.at(-1))).toEqual(['Accepter', 'Déclarer prête', '']);
    TestBed.resetTestingModule();
    const labos = ['EN_SERVICE', 'SUSPENDU'].map((statut, id) => ({ id, statut }));
    expect((await lignes(labos, 'laboratoires')).map((l) => l.at(-1))).toEqual(['Suspendre', 'Reprendre']);
  });

  it('permet d’ouvrir un dossier médical', async () => {
    expect((await lignes(dossiers, 'dossiers', true))[0].at(-1)).toBe('Ouvrir');
  });

  it('propose les formulaires sur les suivis encore ouverts', async () => {
    const suivis = ['ACTIF', 'SANS_REPONSE', 'CLOTURE'].map((statut, id) => ({ id, statut }));
    const actions = (await lignes(suivis, 'suivis')).map((l) => l.at(-1)?.replace(/\s+/g, ' '));
    expect(actions[0]).toBe('Enregistrer une réponseVérifier les réponsesClôturer');
    expect(actions[1]).toBe('Enregistrer une réponseClôturer');
    expect(actions[2]).toBe('');
  });

  it('permet d’annuler un rendez-vous confirmé seulement', async () => {
    const rdv = ['CONFIRME', 'ANNULE'].map((statut, id) => ({ id, statut }));
    expect((await lignes(rdv, 'rendez-vous')).map((l) => l.at(-1))).toEqual(['Annuler le rendez-vous', '']);
  });

  it('un patient demande seulement ses rendez-vous, sans bouton d’action', async () => {
    TestBed.configureTestingModule({
      imports: [ResourceList],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    const auth = TestBed.inject(AuthService);
    auth.roles.set(['patient']);
    auth.username.set('patient-paul-henry');
    const fixture = TestBed.createComponent(ResourceList);
    fixture.componentRef.setInput('key', 'rendez-vous');
    fixture.detectChanges();
    TestBed.inject(HttpTestingController)
      .expectOne((req) => req.url.endsWith('/api/rdv?patientId=patient-paul-henry'))
      .flush([{ id: 1, patientId: 'patient-paul-henry', statut: 'CONFIRME' }]);
    await fixture.whenStable();
    fixture.detectChanges();
    const page = fixture.nativeElement as HTMLElement;
    expect(page.querySelectorAll('tbody tr')).toHaveLength(1);
    expect(page.textContent).not.toContain('Annuler le rendez-vous');
  });
});
