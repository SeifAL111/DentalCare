import { Proposition } from './models/coordination';
import { StatutProthese } from './models/laboratoire';
import { Plan } from './models/plan';

/** Permanent teeth in FDI notation, as drawn on screen: upper arch then lower arch. */
export const DENTS_HAUT = [18, 17, 16, 15, 14, 13, 12, 11, 21, 22, 23, 24, 25, 26, 27, 28];
export const DENTS_BAS = [48, 47, 46, 45, 44, 43, 42, 41, 31, 32, 33, 34, 35, 36, 37, 38];
export const DENTS_FDI = [...DENTS_HAUT, ...DENTS_BAS].sort((a, b) => a - b);

/** Percentage of completed steps. Cancelled steps do not count. */
export function progressionPlan(plan: Pick<Plan, 'etapes'>): number {
  const utiles = plan.etapes.filter((etape) => etape.statut !== 'ANNULEE');
  const faites = utiles.filter((etape) => etape.statut === 'REALISEE').length;
  return utiles.length ? Math.round((faites / utiles.length) * 100) : 0;
}

export const ETAPES_LABO: StatutProthese[] = [
  'EN_ATTENTE',
  'ACCEPTEE',
  'EN_FABRICATION',
  'CONTROLE',
  'PRETE',
  'LIVREE',
  'POSEE',
  'RETOUCHE',
  'ANNULEE',
];

/** Same transitions as CommandeProtheseService; `RETOUCHE` has its own form because it needs a reason. */
const SUIVANT_LABO: Partial<Record<StatutProthese, StatutProthese>> = {
  EN_ATTENTE: 'ACCEPTEE',
  ACCEPTEE: 'EN_FABRICATION',
  EN_FABRICATION: 'CONTROLE',
  CONTROLE: 'PRETE',
  PRETE: 'LIVREE',
  LIVREE: 'POSEE',
  RETOUCHE: 'EN_FABRICATION',
};

export function statutLaboSuivant(statut: StatutProthese): StatutProthese | null {
  return SUIVANT_LABO[statut] ?? null;
}

export function retouchePossible(statut: StatutProthese): boolean {
  return statut === 'CONTROLE' || statut === 'LIVREE' || statut === 'POSEE';
}

/** Seconds left to answer a waiting-list offer, never negative. */
export function secondesRestantes(expireLe: string, maintenant: number): number {
  return Math.max(0, Math.ceil((new Date(expireLe).getTime() - maintenant) / 1000));
}

export type Agent = 'SECRETAIRE' | 'CLINIQUE' | 'LABORATOIRE';

/**
 * Which of the three agents a proposal belongs to. A booking can be moved for two reasons: the
 * patient asked for it (Secrétaire) or the prosthesis is late (Laboratoire).
 */
export function agentPour(
  proposition: Pick<Proposition, 'type' | 'serviceCible' | 'description'>,
): Agent {
  const { type, serviceCible, description } = proposition;
  if (type === 'RELANCER_LABORATOIRE' || serviceCible.toUpperCase().includes('LABO')) {
    return 'LABORATOIRE';
  }
  if (type === 'REPORTER_POSE' && !description.startsWith('Le patient écrit')) {
    return 'LABORATOIRE';
  }
  return serviceCible.toUpperCase().includes('AGENDA') ? 'SECRETAIRE' : 'CLINIQUE';
}

/** Local date as yyyy-mm-dd; `toISOString` would shift the day around midnight. */
export function dateIso(date: Date): string {
  const mois = String(date.getMonth() + 1).padStart(2, '0');
  const jour = String(date.getDate()).padStart(2, '0');
  return `${date.getFullYear()}-${mois}-${jour}`;
}

export function ajouterJours(date: Date, jours: number): Date {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate() + jours);
}

export function lundiDe(date: Date): Date {
  return ajouterJours(date, -((date.getDay() + 6) % 7));
}

/** `Élodie Mercier` → `elodie-mercier`, as patient ids are written in every service. */
export function versIdentifiant(nom: string): string {
  return nom
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-|-$/g, '');
}
