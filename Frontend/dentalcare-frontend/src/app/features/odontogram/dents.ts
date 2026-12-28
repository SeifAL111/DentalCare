import { codeLabel, statutLabel } from '../../shared/util/format';
import { Etape } from '../treatment-plans/plan.models';

/** État d'une dent dans l'odontogramme (enum EtatDent de odontogramme-actes). */
export type EtatDent = 'SAINE' | 'CARIEE' | 'OBTUREE' | 'ABSENTE' | 'IMPLANT' | 'COURONNE';

/** GET /api/odontogrammes/{patientId} */
export interface Odontogramme {
  dents: { dent: number; etat: EtatDent }[];
}

/** Ce que l'arcade affiche pour une dent. */
export interface DentVue {
  etat?: EtatDent;
  etape?: 'planifiee' | 'attente' | 'realisee';
  /** Lu à voix haute et affiché sous le film. */
  texte: string;
}
export type Dents = Record<number, DentVue>;

export const FILM_ETAPES = [
  { cle: 'planifiee', texte: 'Étape à faire' },
  { cle: 'attente', texte: 'Cicatrisation' },
  { cle: 'realisee', texte: 'Étape réalisée' },
];
export const FILM_ETATS = [
  { cle: 'CARIEE', texte: 'Carie' },
  { cle: 'OBTUREE', texte: 'Obturée' },
  { cle: 'COURONNE', texte: 'Couronne' },
  { cle: 'IMPLANT', texte: 'Implant' },
  { cle: 'ABSENTE', texte: 'Absente' },
];

/** Réunit l'état de la bouche (odontogramme) et les étapes des plans, dent par dent. */
export function dentsDuPatient(
  bouche: Odontogramme['dents'],
  etapes: Pick<Etape, 'acteCode' | 'dent' | 'statut'>[],
  acte: (code: string) => string = codeLabel,
): Dents {
  const dents: Dents = {};
  for (const { dent, etat } of bouche) {
    if (etat !== 'SAINE') {
      dents[dent] = { etat, texte: FILM_ETATS.find((e) => e.cle === etat)!.texte.toLowerCase() };
    }
  }
  for (const etape of etapes) {
    if (!etape.dent || etape.statut === 'ANNULEE') continue;
    const avant = dents[etape.dent];
    const couleur = etape.statut === 'REALISEE' ? 'realisee' : etape.statut === 'EN_ATTENTE_CICATRISATION' ? 'attente' : 'planifiee';
    const texte = `${acte(etape.acteCode)}, ${statutLabel(etape.statut)}`.toLowerCase();
    dents[etape.dent] = {
      ...avant,
      // La dent garde la couleur de ce qui reste à faire
      etape: couleur === 'realisee' ? (avant?.etape ?? couleur) : avant?.etape === 'attente' ? 'attente' : couleur,
      texte: avant ? `${avant.texte}, ${texte}` : texte,
    };
  }
  return dents;
}
