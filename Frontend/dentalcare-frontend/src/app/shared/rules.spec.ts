import { peutAcceder } from '../core/navigation';
import { initiales, libelle, nomPersonne, tonDe } from './labels';
import { Proposition } from './models/coordination';
import { EtapePlan } from './models/plan';
import {
  DENTS_FDI,
  agentPour,
  dateIso,
  lundiDe,
  progressionPlan,
  retouchePossible,
  secondesRestantes,
  statutLaboSuivant,
  versIdentifiant,
} from './rules';

function etape(id: number, statut: EtapePlan['statut']): EtapePlan {
  return { id, ordre: id, acteCode: 'DEVIT', dent: 36, statut, bloqueeJusquau: null };
}

describe('treatment plan rules', () => {
  it('counts completed steps and ignores cancelled ones', () => {
    const etapes = [etape(1, 'REALISEE'), etape(2, 'PLANIFIEE'), etape(3, 'ANNULEE')];
    expect(progressionPlan({ etapes })).toBe(50);
    expect(progressionPlan({ etapes: [] })).toBe(0);
  });
});

describe('laboratory rules', () => {
  it('moves an order one status at a time', () => {
    expect(statutLaboSuivant('EN_ATTENTE')).toBe('ACCEPTEE');
    expect(statutLaboSuivant('RETOUCHE')).toBe('EN_FABRICATION');
    expect(statutLaboSuivant('POSEE')).toBeNull();
  });

  it('allows a repair only after a control or a delivery', () => {
    expect(retouchePossible('CONTROLE')).toBe(true);
    expect(retouchePossible('POSEE')).toBe(true);
    expect(retouchePossible('EN_FABRICATION')).toBe(false);
  });
});

describe('agenda rules', () => {
  it('counts down an offer and stops at zero', () => {
    const expireLe = '2026-12-28T10:15:00';
    const expiration = new Date(expireLe).getTime();
    expect(secondesRestantes(expireLe, expiration - 90_000)).toBe(90);
    expect(secondesRestantes(expireLe, expiration + 1_000)).toBe(0);
  });

  it('finds the Monday of a week, even from a Sunday or across a year', () => {
    expect(dateIso(lundiDe(new Date(2027, 0, 3)))).toBe('2026-12-28');
    expect(dateIso(lundiDe(new Date(2026, 11, 28)))).toBe('2026-12-28');
  });
});

describe('shared rules', () => {
  it('lists the 32 permanent teeth and no invalid number', () => {
    expect(DENTS_FDI).toHaveLength(32);
    expect(DENTS_FDI).not.toContain(19);
  });

  it('routes a proposal to the agent of the targeted service', () => {
    const agent = (
      type: Proposition['type'],
      serviceCible: string,
      description = 'Couronne en retard',
    ) => agentPour({ type, serviceCible, description });
    expect(agent('RELANCER_PATIENT', 'AGENDA', 'Le patient écrit : « ... »')).toBe('SECRETAIRE');
    expect(agent('REPORTER_POSE', 'AGENDA', 'Le patient écrit : « ... »')).toBe('SECRETAIRE');
    expect(agent('REPORTER_POSE', 'AGENDA')).toBe('LABORATOIRE');
    expect(agent('RELANCER_LABORATOIRE', 'LABORATOIRE')).toBe('LABORATOIRE');
    expect(agent(null, 'PLAN')).toBe('CLINIQUE');
    expect(agent('RELANCER_PATIENT', 'SUIVI')).toBe('CLINIQUE');
  });

  it('hides clinical pages from the roles that do not need them', () => {
    expect(peutAcceder('DENTISTE', '/odontogramme')).toBe(true);
    expect(peutAcceder('SECRETAIRE', '/dossiers')).toBe(true);
    expect(peutAcceder('PATIENT', '/dossiers')).toBe(false);
    expect(peutAcceder('LABORATOIRE', '/coordination')).toBe(false);
    expect(peutAcceder('ADMIN', '/parametres')).toBe(true);
  });

  it('writes names and ids the same way in both directions', () => {
    expect(nomPersonne('patient-camille-dubois')).toBe('Camille Dubois');
    expect(nomPersonne('patient-elodie-mercier')).toBe('Élodie Mercier');
    expect(nomPersonne('praticien-moreau')).toBe('Dr Moreau');
    expect(nomPersonne('PRAT-001')).toBe('Praticien 1');
    expect(nomPersonne('systeme')).toBe('Système');
    expect(initiales('patient-camille-dubois')).toBe('CD');
    expect(versIdentifiant(' Élodie  Mercier ')).toBe('elodie-mercier');
  });

  it('keeps an unknown code readable', () => {
    expect(libelle('EN_COURS')).toBe('En cours');
    expect(libelle('NOUVEAU_STATUT')).toBe('Nouveau statut');
    expect(tonDe('EN_ALERTE')).toBe('danger');
    expect(tonDe('NOUVEAU_STATUT')).toBe('');
  });
});
