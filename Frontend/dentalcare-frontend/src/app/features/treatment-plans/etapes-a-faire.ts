import { codeLabel } from '../../shared/util/format';
import { Etape, Plan } from './plan.models';

export interface EtapeAFaire {
  planId: number;
  etape: Etape;
  label: string;
}

/** Étapes non réalisées des plans acceptés ou en cours, dans l'ordre. */
export function etapesAFaire(plans: Plan[]): EtapeAFaire[] {
  return plans
    .filter((plan) => plan.statut === 'ACCEPTE' || plan.statut === 'EN_COURS')
    .flatMap((plan) =>
      plan.etapes
        .filter((etape) => etape.statut !== 'REALISEE')
        .sort((a, b) => a.ordre - b.ordre)
        .map((etape) => ({
          planId: plan.id,
          etape,
          label: `Plan ${plan.id} · étape ${etape.ordre} · ${codeLabel(etape.acteCode)}${etape.dent ? ` · dent ${etape.dent}` : ''}`,
        })),
    );
}

/** plan-traitement impose l'ordre : seule la première étape de chaque plan est possible, si elle n'est pas bloquée. */
export function prochainesEtapes(plans: Plan[]): EtapeAFaire[] {
  const etapes = etapesAFaire(plans);
  return etapes
    .filter((e) => etapes.find((autre) => autre.planId === e.planId) === e)
    .filter((e) => e.etape.statut === 'PLANIFIEE');
}
