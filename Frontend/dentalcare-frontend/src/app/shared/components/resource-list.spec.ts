import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { SERVICE_PAGES } from '../models/service-pages';
import { ResourceList } from './resource-list';

describe('ResourceList', () => {
  /** Affiche la page « dossiers » avec la réponse donnée et renvoie le texte de chaque ligne. */
  async function lignes(reponse: unknown, key = 'dossiers'): Promise<string[][]> {
    TestBed.configureTestingModule({
      imports: [ResourceList],
      providers: [provideHttpClient(), provideHttpClientTesting()],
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
      Array.from(tr.querySelectorAll('td')).map((td) => td.textContent?.trim() ?? ''),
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
});
