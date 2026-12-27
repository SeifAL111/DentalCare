import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ArcadeDentaire } from './arcade-dentaire';
import { dentsDuPatient } from './dents';

describe('ArcadeDentaire', () => {
  let fixture: ComponentFixture<ArcadeDentaire>;
  const dent = (numero: number) => (fixture.nativeElement as HTMLElement).querySelector<SVGElement>(`#dent-${numero}`)!;

  beforeEach(() => {
    fixture = TestBed.createComponent(ArcadeDentaire);
    fixture.componentRef.setInput('dents', dentsDuPatient(
      [{ dent: 11, etat: 'SAINE' }, { dent: 48, etat: 'ABSENTE' }],
      [
        { dent: 16, acteCode: 'DEVIT', statut: 'REALISEE' },
        { dent: 36, acteCode: 'DEVIT', statut: 'REALISEE' },
        { dent: 36, acteCode: 'POSE_COURONNE', statut: 'EN_ATTENTE_CICATRISATION' },
        { dent: null, acteCode: 'DETARTRAGE', statut: 'PLANIFIEE' },
      ],
    ));
    fixture.detectChanges();
  });

  it('dessine les 32 dents dans l’ordre du film', () => {
    const numeros = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('.numero')).map((t) => Number(t.textContent));
    expect(numeros).toEqual([
      18, 17, 16, 15, 14, 13, 12, 11, 21, 22, 23, 24, 25, 26, 27, 28,
      48, 47, 46, 45, 44, 43, 42, 41, 31, 32, 33, 34, 35, 36, 37, 38,
    ]);
  });

  it('annonce l’état de chaque dent', () => {
    expect(dent(16).getAttribute('aria-label')).toBe('Dent 16, dévitalisation, réalisée');
    expect(dent(48).getAttribute('aria-label')).toBe('Dent 48, absente');
    expect(dent(11).getAttribute('aria-label')).toBe('Dent 11, saine');
  });

  it('une dent garde la couleur de l’étape qui reste à faire', () => {
    expect(dent(16).classList).toContain('realisee');
    expect(dent(36).classList).toContain('attente');
  });

  it('un clic choisit la dent et affiche son état', () => {
    dent(36).dispatchEvent(new MouseEvent('click', { bubbles: true }));
    fixture.detectChanges();
    expect(fixture.componentInstance.choisie()).toBe(36);
    expect(dent(36).getAttribute('aria-pressed')).toBe('true');
    expect((fixture.nativeElement as HTMLElement).querySelector('.lecture')?.textContent).toContain('Dent 36, dévitalisation, réalisée, pose couronne, cicatrisation');
  });

  it('se parcourt au clavier : flèches puis Entrée', () => {
    document.body.appendChild(fixture.nativeElement);
    dent(18).dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowRight', bubbles: true }));
    expect(document.activeElement?.id).toBe('dent-17');
    dent(17).dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowDown', bubbles: true }));
    expect(document.activeElement?.id).toBe('dent-47');
    dent(47).dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', bubbles: true }));
    expect(fixture.componentInstance.choisie()).toBe(47);
  });

  it('la légende ne montre que les états présents', () => {
    const legende = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('.legende li')).map((li) => li.textContent);
    expect(legende).toEqual(['Cicatrisation', 'Étape réalisée', 'Absente']);
  });
});
