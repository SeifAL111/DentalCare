import { Component, ElementRef, computed, inject, input, model, signal } from '@angular/core';
import { Dents, FILM_ETATS, FILM_ETAPES } from './dents';

/**
 * Dessin de chaque type de dent, dans une boîte de 100 de large. Le bord qui mord est à y = 0,
 * la racine monte (y négatif). « couronne » est la partie visible en bouche.
 */
const FORMES = {
  incisive: {
    dent: 'M12 0Q50 7 88 0C97-30 92-70 76-92C73-150 62-205 50-222C38-205 27-150 24-92C8-70 3-30 12 0Z',
    couronne: 'M12 0Q50 7 88 0C97-30 92-70 76-92Q50-74 24-92C8-70 3-30 12 0Z',
    nerf: 'M50-56C60-80 55-160 50-196C45-160 40-80 50-56Z',
  },
  canine: {
    dent: 'M50 9C70 2 90-14 93-34C95-62 86-82 78-98C74-170 62-235 50-250C38-235 26-170 22-98C14-82 5-62 7-34C10-14 30 2 50 9Z',
    couronne: 'M50 9C70 2 90-14 93-34C95-62 86-82 78-98Q50-78 22-98C14-82 5-62 7-34C10-14 30 2 50 9Z',
    nerf: 'M50-58C61-84 55-180 50-222C45-180 39-84 50-58Z',
  },
  premolaire: {
    dent: 'M28 4Q40-5 50-8Q60-5 72 4C92 0 98-28 94-50C92-72 84-84 78-94C74-150 64-200 52-215C40-200 28-150 22-94C16-84 8-72 6-50C2-28 8 0 28 4Z',
    couronne: 'M28 4Q40-5 50-8Q60-5 72 4C92 0 98-28 94-50C92-72 84-84 78-94Q50-74 22-94C16-84 8-72 6-50C2-28 8 0 28 4Z',
    nerf: 'M50-58C62-84 56-150 51-188C45-150 38-84 50-58Z',
  },
  molaire: {
    dent: 'M20 3Q32-7 42-4Q50-12 58-4Q68-7 80 3C98-2 101-30 97-50C96-66 92-76 90-86C92-130 90-175 78-196C66-180 62-130 56-112Q50-104 44-112C38-130 34-180 22-196C10-175 8-130 10-86C8-76 4-66 3-50C-1-30 2-2 20 3Z',
    couronne: 'M20 3Q32-7 42-4Q50-12 58-4Q68-7 80 3C98-2 101-30 97-50C96-66 92-76 90-86Q50-70 10-86C8-76 4-66 3-50C-1-30 2-2 20 3Z',
    nerf: 'M32-58Q50-48 68-58C80-80 82-130 78-170C72-130 68-92 58-80Q50-74 42-80C32-92 28-130 22-170C18-130 20-80 32-58Z',
  },
};

/** De l'incisive centrale (1) à la dent de sagesse (8) : forme et largeur sur le film. */
const RANGEE: [keyof typeof FORMES, number][] = [
  ['incisive', 58], ['incisive', 47], ['canine', 54], ['premolaire', 53],
  ['premolaire', 53], ['molaire', 68], ['molaire', 68], ['molaire', 62],
];

/** Place les 32 dents sur la courbe d'une radio panoramique : les bords remontent, comme un sourire. */
function placerDents() {
  const dents = [];
  for (const quadrant of [1, 2, 4, 3]) {
    const haut = quadrant <= 2;
    const cote = quadrant === 2 || quadrant === 3 ? 1 : -1; // le côté gauche du patient est à droite du film
    let bord = 1;
    for (const [i, [forme, largeur]] of RANGEE.entries()) {
      const x = bord + largeur / 2;
      bord += largeur + 2;
      const angle = -cote * ((100 * x) / 480 ** 2) * (180 / Math.PI);
      const place = `translate(${500 + cote * x} ${232 - 50 * (x / 480) ** 2 + (haut ? -5 : 5)}) rotate(${angle})`;
      dents.push({
        numero: quadrant * 10 + i + 1,
        haut,
        forme: FORMES[forme],
        place,
        taille: `scale(${(cote * largeur) / 100} ${haut ? 0.62 : -0.62}) translate(-50 0)`,
      });
    }
  }
  // Ordre de lecture du film, de gauche à droite : 18…11 21…28 puis 48…41 31…38
  return [...dents.slice(0, 8).reverse(), ...dents.slice(8, 16), ...dents.slice(16, 24).reverse(), ...dents.slice(24)];
}

const FILM = placerDents();

/** Les 32 dents dessinées comme une radio panoramique. On clique sur une dent pour la choisir. */
@Component({
  selector: 'app-arcade-dentaire',
  template: `
    <svg viewBox="0 -18 1000 474" role="group" aria-label="Arcade dentaire, 32 dents" (keydown)="naviguer($event)">
      @for (d of film; track d.numero) {
        <g class="dent {{ dents()[d.numero]?.etape }} {{ dents()[d.numero]?.etat }}"
           role="button" [id]="'dent-' + d.numero"
           [class.choisie]="d.numero === choisie()" [class.allumage]="allumage()"
           [style.--rang]="rang(d.numero)"
           [attr.aria-label]="description(d.numero)" [attr.aria-pressed]="d.numero === choisie()"
           [attr.tabindex]="d.numero === atteignable() ? 0 : -1"
           (click)="choisir(d.numero)" (mouseenter)="survolee.set(d.numero)" (mouseleave)="survolee.set(null)">
          <title>{{ description(d.numero) }}</title>
          <g [attr.transform]="d.place">
            <g [attr.transform]="d.taille">
              <rect class="zone" x="0" y="-255" width="100" height="262" />
              <path class="corps" [attr.d]="d.forme.dent" />
              <path class="couleur" [attr.d]="d.forme.dent" />
              <path class="nerf" [attr.d]="d.forme.nerf" />
              <path class="email" [attr.d]="d.forme.couronne" />
              @switch (dents()[d.numero]?.etat) {
                @case ('OBTUREE') { <path class="metal" d="M28-10Q50-2 72-10Q76-34 58-36Q50-30 42-36Q24-34 28-10Z" /> }
                @case ('CARIEE') { <path class="carie" d="M66 2Q92 0 97-36Q72-40 66 2Z" /> }
                @case ('COURONNE') { <path class="metal" [attr.d]="d.forme.couronne" /> }
                @case ('IMPLANT') {
                  <path class="metal" [attr.d]="d.forme.couronne" />
                  <path class="metal vis" d="M36-96H64L60-112H64L59-128H62L57-144H60L55-160H57L50-184L43-160H45L40-144H43L38-128H41L36-112H40Z" />
                }
              }
            </g>
            <g [attr.transform]="'translate(0 ' + (d.haut ? -176 : 176) + ')'">
              <rect class="fond-numero" x="-19" y="-14" width="38" height="28" rx="4" />
              <text class="numero" text-anchor="middle" dominant-baseline="central">{{ d.numero }}</text>
            </g>
          </g>
        </g>
      }
    </svg>
    <div class="pied">
      <p class="lecture" aria-live="polite">{{ lecture() }}</p>
      <ul class="legende" aria-label="Légende">
        @for (item of legende(); track item.cle) {
          <li><span class="repere {{ item.cle }}"></span>{{ item.texte }}</li>
        }
      </ul>
    </div>
  `,
  styleUrl: './arcade-dentaire.scss',
})
export class ArcadeDentaire {
  private readonly page = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;

  /** État des dents par numéro FDI. Une dent absente de la liste est saine et sans étape. */
  readonly dents = input<Dents>({});
  /** Dent sélectionnée, dans les deux sens : [(choisie)]="dent" */
  readonly choisie = model<number | null>(null);
  /** Les dents du plan s'allument une par une à l'ouverture. */
  readonly allumage = input(false);
  /** Texte affiché quand aucune dent n'est montrée. */
  readonly aide = input('Choisissez une dent pour lire son état.');

  protected readonly film = FILM;
  protected readonly survolee = signal<number | null>(null);

  /** Une seule dent est atteinte avec Tab, puis les flèches passent de l'une à l'autre. */
  protected readonly atteignable = computed(() => this.choisie() ?? 18);
  protected readonly lecture = computed(() => {
    const dent = this.survolee() ?? this.choisie();
    return dent ? this.description(dent) : this.aide();
  });

  /** Seulement les états présents dans cette bouche. */
  protected readonly legende = computed(() => {
    const dents = Object.values(this.dents());
    return [
      ...FILM_ETAPES.filter((e) => dents.some((d) => d.etape === e.cle)),
      ...FILM_ETATS.filter((e) => dents.some((d) => d.etat === e.cle)),
    ];
  });

  private readonly allumees = computed(() =>
    FILM.map((d) => d.numero).filter((numero) => this.dents()[numero]?.etape),
  );

  protected description(numero: number): string {
    return `Dent ${numero}, ${this.dents()[numero]?.texte ?? 'saine'}`;
  }

  /** Moment où la dent s'allume, entre 0 et 1 : la durée totale ne dépend pas du nombre de dents. */
  protected rang(numero: number): number {
    return Math.max(0, this.allumees().indexOf(numero)) / Math.max(1, this.allumees().length);
  }

  protected choisir(numero: number): void {
    this.choisie.set(numero);
  }

  protected naviguer(event: KeyboardEvent): void {
    const numero = Number((event.target as Element).id.replace('dent-', ''));
    if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault();
      this.choisir(numero);
      return;
    }
    const pas = { ArrowLeft: -1, ArrowRight: 1, ArrowUp: -16, ArrowDown: 16 }[event.key];
    const suivante = pas && FILM[FILM.findIndex((d) => d.numero === numero) + pas];
    if (suivante) {
      event.preventDefault();
      this.survolee.set(suivante.numero);
      this.page.querySelector<SVGElement>(`#dent-${suivante.numero}`)?.focus();
    }
  }
}
