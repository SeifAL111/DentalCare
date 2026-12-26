import { CellType } from '../util/format';

export interface Column {
  key: string;
  label: string;
  type?: CellType | 'status';
}

/** Bouton d'une ligne : appelle un PATCH du microservice après confirmation. */
export interface RowAction {
  label: string;
  /** Statut dans lequel le bouton est proposé. */
  statut: string;
  /** Adresse appelée ; user = utilisateur connecté (Keycloak). */
  path: (id: unknown, user: string) => string;
  title: string;
  text: string;
  done: string;
}

/** Pages de consultation des autres microservices (toutes via l'API Gateway). */
export interface ServicePage {
  key: string;
  title: string;
  description: string;
  service: string;
  path: string;
  empty: string;
  columns: Column[];
  /** Affiche « Prendre rendez-vous » sur chaque ligne (patientId + acteCode). */
  booking?: boolean;
  /** Affiche « Ouvrir » : le dossier médical complet, en lecture seule. */
  record?: boolean;
  actions?: RowAction[];
}

export const SERVICE_PAGES: ServicePage[] = [
  {
    key: 'dossiers', title: 'Dossiers médicaux', service: 'dossier-medical', path: '/api/dossiers', record: true,
    description: 'Allergies, groupe sanguin et contact des patients.',
    empty: 'Aucun dossier médical.',
    columns: [
      { key: 'id', label: 'N°' },
      { key: 'patientId', label: 'Patient', type: 'person' },
      { key: 'statutAllergies', label: 'Allergies', type: 'status' },
      { key: 'groupeSanguin', label: 'Groupe sanguin' },
      { key: 'medecinTraitant', label: 'Médecin traitant' },
      { key: 'observations', label: 'Observations' },
      { key: 'misAJourLe', label: 'Mis à jour', type: 'datetime' },
    ],
  },
  {
    key: 'rendez-vous', title: 'Rendez-vous', service: 'agenda-clinique', path: '/api/rdv',
    description: 'Créneaux réservés, par patient et par praticien.',
    empty: 'Aucun rendez-vous réservé.',
    columns: [
      { key: 'patientId', label: 'Patient', type: 'person' },
      { key: 'acteCode', label: 'Acte', type: 'code' },
      { key: 'debut', label: 'Début', type: 'datetime' },
      { key: 'dureeMinutes', label: 'Durée (min)' },
      { key: 'praticienId', label: 'Praticien', type: 'person' },
      { key: 'fauteuilNumero', label: 'Fauteuil' },
      { key: 'urgence', label: 'Urgence' },
      { key: 'statut', label: 'Statut', type: 'status' },
    ],
  },
  {
    key: 'a-planifier', title: 'Actes à planifier', service: 'agenda-clinique', path: '/api/rdv/a-planifier', booking: true,
    description: 'Actes des plans acceptés, reçus par RabbitMQ, sans rendez-vous.',
    empty: 'Aucun acte en attente. La liste se remplit quand un plan est accepté.',
    columns: [
      { key: 'planId', label: 'Plan n°' },
      { key: 'patientId', label: 'Patient', type: 'person' },
      { key: 'acteCode', label: 'Acte', type: 'code' },
      { key: 'recuLe', label: 'Reçu le', type: 'datetime' },
    ],
  },
  {
    key: 'fauteuils', title: 'Fauteuils', service: 'agenda-clinique', path: '/api/fauteuils',
    description: 'Fauteuils du cabinet et leur salle.',
    empty: 'Aucun fauteuil.',
    columns: [
      { key: 'numero', label: 'Fauteuil' },
      { key: 'salle', label: 'Salle' },
      { key: 'actif', label: 'En service' },
    ],
  },
  {
    key: 'laboratoires', title: 'Laboratoires', service: 'laboratoire-protheses', path: '/api/laboratoires',
    description: 'Laboratoires partenaires et leurs coordonnées.',
    empty: 'Aucun laboratoire.',
    columns: [
      { key: 'nom', label: 'Nom' },
      { key: 'adresse', label: 'Adresse' },
      { key: 'telephone', label: 'Téléphone' },
      { key: 'email', label: 'E-mail' },
    ],
  },
  {
    key: 'protheses-en-retard', title: 'Prothèses en retard', service: 'laboratoire-protheses', path: '/api/protheses/en-retard',
    description: 'Commandes dont la date promise est dépassée.',
    empty: 'Aucune prothèse en retard.',
    columns: [
      { key: 'typeProthese', label: 'Prothèse' },
      { key: 'patientId', label: 'Patient', type: 'person' },
      { key: 'laboratoire', label: 'Laboratoire' },
      { key: 'dateDemande', label: 'Demandée le', type: 'date' },
      { key: 'datePromesse', label: 'Promise le', type: 'date' },
      { key: 'statut', label: 'Statut', type: 'status' },
    ],
  },
  {
    key: 'protocoles', title: 'Protocoles de suivi', service: 'suivi-postoperatoire', path: '/api/protocoles',
    description: 'Consignes et questions posées après chaque acte.',
    empty: 'Aucun protocole.',
    columns: [
      { key: 'acteCode', label: 'Acte', type: 'code' },
      { key: 'jours', label: 'Jours de contrôle', type: 'days' },
      { key: 'consignes', label: 'Consignes' },
      { key: 'questions', label: 'Questions', type: 'count' },
    ],
  },
  {
    key: 'suivis-en-alerte', title: 'Suivis en alerte', service: 'suivi-postoperatoire', path: '/api/suivis/alertes',
    description: 'Patients dont une réponse dépasse le seuil d’alerte.',
    empty: 'Aucun suivi en alerte.',
    actions: [
      {
        label: 'Prendre en charge', statut: 'EN_ALERTE', path: (id) => `/api/suivis/${id}/prendre-en-charge`,
        title: 'Prendre en charge ce suivi ?', text: "Il quitte la liste des alertes. Contactez ensuite le patient.",
        done: 'Suivi pris en charge.',
      },
      {
        label: 'Clôturer', statut: 'EN_ALERTE', path: (id) => `/api/suivis/${id}/cloturer`,
        title: 'Clôturer ce suivi ?', text: 'Un suivi clôturé ne peut pas être rouvert.', done: 'Suivi clôturé.',
      },
    ],
    columns: [
      { key: 'patientId', label: 'Patient', type: 'person' },
      { key: 'acteCode', label: 'Acte', type: 'code' },
      { key: 'renforce', label: 'Suivi renforcé' },
      { key: 'dateOuverture', label: 'Ouvert le', type: 'datetime' },
      { key: 'statut', label: 'Statut', type: 'status' },
    ],
  },
  {
    key: 'propositions', title: 'Propositions', service: 'coordination-intelligente', path: '/api/propositions',
    description: 'Actions suggérées, validées par un praticien.',
    empty: 'Aucune proposition.',
    actions: [
      {
        label: 'Approuver', statut: 'EN_ATTENTE', path: (id, user) => `/api/propositions/${id}/approuver?decidePar=${encodeURIComponent(user)}`,
        title: 'Approuver cette proposition ?', text: "La décision est définitive et inscrite dans le journal d'audit.",
        done: 'Proposition approuvée.',
      },
      {
        label: 'Refuser', statut: 'EN_ATTENTE', path: (id, user) => `/api/propositions/${id}/rejeter?decidePar=${encodeURIComponent(user)}`,
        title: 'Refuser cette proposition ?', text: "La décision est définitive et inscrite dans le journal d'audit.",
        done: 'Proposition refusée.',
      },
    ],
    columns: [
      { key: 'id', label: 'N°' },
      { key: 'titre', label: 'Proposition' },
      { key: 'description', label: 'Description' },
      { key: 'patientId', label: 'Patient', type: 'person' },
      { key: 'serviceCible', label: 'Service', type: 'code' },
      { key: 'statut', label: 'Statut', type: 'status' },
      { key: 'decidePar', label: 'Décidé par', type: 'person' },
    ],
  },
  {
    key: 'audit', title: "Journal d'audit", service: 'coordination-intelligente', path: '/api/audit',
    description: 'Qui a fait quoi, et quand.',
    empty: 'Aucune action enregistrée.',
    columns: [
      { key: 'horodatage', label: 'Date', type: 'datetime' },
      { key: 'action', label: 'Action', type: 'code' },
      { key: 'acteur', label: 'Auteur', type: 'person' },
      { key: 'detail', label: 'Détail' },
    ],
  },
];
