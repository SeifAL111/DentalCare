import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { formatCell, personName, statutLabel, statutTone } from './format';

describe('format', () => {
  beforeAll(() => registerLocaleData(localeFr));

  it('traduit les statuts et garde un texte lisible pour un statut inconnu', () => {
    expect(statutLabel('EN_ATTENTE_CICATRISATION')).toBe('Cicatrisation');
    expect(statutLabel('NOUVEAU_STATUT')).toBe('Nouveau statut');
    expect(statutTone('NOUVEAU_STATUT')).toBe('neutral');
  });

  it('affiche le nom à partir de l’identifiant', () => {
    expect(personName('patient-elodie-mercier')).toBe('Elodie Mercier');
    expect(personName('PAT-001')).toBe('PAT-001');
    expect(personName('PRAT-001')).toBe('Praticien 1');
    expect(personName('systeme')).toBe('Système');
  });

  it('formate les cellules selon leur type', () => {
    expect(formatCell(null)).toBe('–');
    expect(formatCell('PROPOSITION_CREEE', 'code')).toBe('Proposition créée');
    expect(formatCell('MESSAGE_AJOUTE', 'code')).toBe('Message ajouté');
    expect(formatCell('HYGIENE', 'code')).toBe('Hygiène');
    expect(formatCell(false)).toBe('Non');
    expect(formatCell([1, 3], 'days')).toBe('J+1, J+3');
    expect(formatCell({ id: 1, nom: 'Labo Sfax' })).toBe('Labo Sfax');
    expect(formatCell('2026-12-23', 'date')).toBe('23 déc. 2026');
  });
});
