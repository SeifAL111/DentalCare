/** Pages de consultation des autres microservices (toutes via l'API Gateway). */
export interface ServicePage {
  key: string;
  title: string;
  service: string;
  path: string;
}

export const SERVICE_PAGES: ServicePage[] = [
  { key: 'dossiers', title: 'Dossiers médicaux', service: 'dossier-medical', path: '/api/dossiers' },
  { key: 'rendez-vous', title: 'Rendez-vous', service: 'agenda-clinique', path: '/api/rdv' },
  { key: 'fauteuils', title: 'Fauteuils', service: 'agenda-clinique', path: '/api/fauteuils' },
  { key: 'laboratoires', title: 'Laboratoires', service: 'laboratoire-protheses', path: '/api/laboratoires' },
  { key: 'protheses-en-retard', title: 'Prothèses en retard', service: 'laboratoire-protheses', path: '/api/protheses/en-retard' },
  { key: 'protocoles', title: 'Protocoles de suivi', service: 'suivi-postoperatoire', path: '/api/protocoles' },
  { key: 'suivis-en-alerte', title: 'Suivis en alerte', service: 'suivi-postoperatoire', path: '/api/suivis/alertes' },
  { key: 'propositions', title: 'Propositions', service: 'coordination-intelligente', path: '/api/propositions' },
  { key: 'audit', title: "Journal d'audit", service: 'coordination-intelligente', path: '/api/audit' },
];
