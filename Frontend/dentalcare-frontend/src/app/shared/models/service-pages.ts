import { CellType } from '../util/format';

export interface Column {
  key: string;
  label: string;
  type?: CellType | 'status';
  /** Statut affiché en badge quand la valeur est présente ou vraie, « – » sinon. */
  badge?: string;
}

/** Bouton d'une ligne : appelle un PATCH du microservice après confirmation. */
export interface RowAction {
  label: string;
  /** Statuts dans lesquels le bouton est proposé. */
  statut: string | string[];
  /** Adresse appelée. Le service lit l'utilisateur dans le token. */
  path: (id: unknown) => string;
  title: string;
  text: string;
  done: string;
  /** Champ de la ligne qui contient le message envoyé au patient par cette action. */
  message?: string;
}

/** Bouton qui ouvre un petit formulaire (voir FORMULAIRES dans resource-list.ts). */
export interface FormButton {
  label: string;
  form: 'acte' | 'reponse' | 'verification' | 'commande' | 'message';
  /** Sur une ligne : statuts dans lesquels le bouton est proposé. */
  statuts?: string[];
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
  /** Formulaire de création, en haut de la page. */
  create?: FormButton;
  /** Formulaires proposés sur chaque ligne. */
  forms?: FormButton[];
}

/** Fait passer une commande de prothèse d'un statut au suivant. */
function commande(label: string, statut: string, suivant: string, text: string): RowAction {
  return {
    label, statut, text, path: (id) => `/api/protheses/${id}/statut?statut=${suivant}`,
    title: `${label} ?`, done: 'Commande mise à jour.',
  };
}

const SUIVI_OUVERT = ['ACTIF', 'SANS_REPONSE', 'EN_ALERTE', 'PRIS_EN_CHARGE'];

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
    actions: [
      {
        label: 'Annuler le rendez-vous', statut: 'CONFIRME', path: (id) => `/api/rdv/${id}/annuler`,
        title: 'Annuler ce rendez-vous ?', text: "Le créneau est libéré et offert 15 minutes au premier patient de la liste d'attente qui convient.",
        done: 'Rendez-vous annulé (événement RabbitMQ creneau.libere).',
      },
    ],
    columns: [
      { key: 'patientId', label: 'Patient', type: 'person' },
      { key: 'acteCode', label: 'Acte', type: 'code' },
      { key: 'debut', label: 'Début', type: 'datetime' },
      { key: 'dureeMinutes', label: 'Durée (min)' },
      { key: 'praticienId', label: 'Praticien', type: 'person' },
      { key: 'fauteuilNumero', label: 'Fauteuil' },
      { key: 'urgence', label: 'Urgence', badge: 'URGENT' },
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
      { key: 'prothesePreteLe', label: 'Laboratoire', badge: 'PROTHESE_PRETE' },
    ],
  },
  {
    key: 'fauteuils', title: 'Fauteuils', service: 'agenda-clinique', path: '/api/fauteuils',
    description: 'Fauteuils de la clinique et leur salle.',
    empty: 'Aucun fauteuil.',
    columns: [
      { key: 'numero', label: 'Fauteuil' },
      { key: 'salle', label: 'Salle' },
      { key: 'actif', label: 'En service' },
    ],
  },
  {
    key: 'actes', title: 'Actes réalisés', service: 'odontogramme-actes', path: '/api/actes/recents',
    description: 'Les 50 derniers actes enregistrés sur les dents des patients.',
    empty: 'Aucun acte enregistré.',
    create: { label: 'Enregistrer un acte', form: 'acte' },
    columns: [
      { key: 'id', label: 'N°' },
      { key: 'patientId', label: 'Patient', type: 'person' },
      { key: 'dent', label: 'Dent' },
      { key: 'typeActe', label: 'Acte', type: 'code' },
      { key: 'date', label: 'Date', type: 'datetime' },
      { key: 'etapePlanId', label: 'Étape du plan' },
      { key: 'dentisteId', label: 'Dentiste', type: 'person' },
    ],
  },
  {
    key: 'laboratoires', title: 'Laboratoires', service: 'laboratoire-protheses', path: '/api/laboratoires',
    description: 'Laboratoires partenaires et leurs coordonnées.',
    empty: 'Aucun laboratoire.',
    actions: [
      {
        label: 'Suspendre', statut: 'EN_SERVICE', path: (id) => `/api/laboratoires/${id}/suspendre`,
        title: 'Suspendre ce laboratoire ?', text: "Il ne reçoit plus de commande. Celles en cours continuent. Si tous les laboratoires sont suspendus, l'acceptation d'un plan avec couronne est annulée.",
        done: 'Laboratoire suspendu.',
      },
      {
        label: 'Reprendre', statut: 'SUSPENDU', path: (id) => `/api/laboratoires/${id}/reprendre`,
        title: 'Reprendre les commandes ?', text: 'Le laboratoire reçoit de nouveau les commandes des plans acceptés.', done: 'Laboratoire de nouveau en service.',
      },
    ],
    columns: [
      { key: 'nom', label: 'Nom' },
      { key: 'statut', label: 'Statut', type: 'status' },
      { key: 'adresse', label: 'Adresse' },
      { key: 'telephone', label: 'Téléphone' },
      { key: 'email', label: 'E-mail' },
    ],
  },
  {
    key: 'protheses', title: 'Commandes de prothèses', service: 'laboratoire-protheses', path: '/api/protheses',
    description: 'Créées par RabbitMQ quand un plan avec couronne est accepté.',
    create: { label: 'Nouvelle commande', form: 'commande' },
    empty: 'Aucune commande.',
    actions: [
      commande('Accepter', 'EN_ATTENTE', 'ACCEPTEE', 'Le laboratoire prend la commande.'),
      commande('Lancer la fabrication', 'ACCEPTEE', 'EN_FABRICATION', "La commande ne peut plus être annulée si le plan est abandonné."),
      commande('Contrôler', 'EN_FABRICATION', 'CONTROLE', 'La prothèse est fabriquée et passe au contrôle.'),
      commande('Déclarer prête', 'CONTROLE', 'PRETE', "L'agenda et la coordination sont prévenus par RabbitMQ (événement prothese.prete)."),
      commande('Livrer', 'PRETE', 'LIVREE', 'La prothèse est envoyée à la clinique.'),
      commande('Déclarer posée', 'LIVREE', 'POSEE', 'La prothèse est posée chez le patient.'),
    ],
    columns: [
      { key: 'id', label: 'N°' },
      { key: 'patientId', label: 'Patient', type: 'person' },
      { key: 'typeProthese', label: 'Prothèse' },
      { key: 'planId', label: 'Plan n°' },
      { key: 'laboratoire', label: 'Laboratoire' },
      { key: 'datePromesse', label: 'Promise le', type: 'date' },
      { key: 'statut', label: 'Statut', type: 'status' },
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
    key: 'suivis', title: 'Suivis post-opératoires', service: 'suivi-postoperatoire', path: '/api/suivis',
    description: 'Ouverts quand un acte est réalisé et qu’un protocole existe.',
    empty: 'Aucun suivi.',
    forms: [
      { label: 'Enregistrer une réponse', form: 'reponse', statuts: SUIVI_OUVERT },
      { label: 'Vérifier les réponses', form: 'verification', statuts: ['ACTIF'] },
    ],
    actions: [
      {
        label: 'Clôturer', statut: SUIVI_OUVERT, path: (id) => `/api/suivis/${id}/cloturer`,
        title: 'Clôturer ce suivi ?', text: "La cicatrisation est confirmée : l'étape suivante du plan sur cette dent est débloquée. Un suivi clôturé ne peut pas être rouvert.",
        done: 'Suivi clôturé (événement RabbitMQ suivi.cicatrisation.confirmee).',
      },
    ],
    columns: [
      { key: 'id', label: 'N°' },
      { key: 'patientId', label: 'Patient', type: 'person' },
      { key: 'acteCode', label: 'Acte', type: 'code' },
      { key: 'renforce', label: 'Suivi renforcé' },
      { key: 'dateOuverture', label: 'Ouvert le', type: 'datetime' },
      { key: 'statut', label: 'Statut', type: 'status' },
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
    create: { label: 'Message d’un patient', form: 'message' },
    actions: [
      {
        label: 'Approuver', statut: 'EN_ATTENTE', path: (id) => `/api/propositions/${id}/approuver`,
        title: 'Approuver cette proposition ?', text: "La décision est définitive et inscrite dans le journal d'audit.",
        done: 'Proposition approuvée.', message: 'messagePatient',
      },
      {
        label: 'Refuser', statut: 'EN_ATTENTE', path: (id) => `/api/propositions/${id}/rejeter`,
        title: 'Refuser cette proposition ?', text: "La décision est définitive et inscrite dans le journal d'audit.",
        done: 'Proposition refusée.',
      },
    ],
    columns: [
      { key: 'id', label: 'N°' },
      { key: 'titre', label: 'Proposition' },
      { key: 'description', label: 'Description' },
      { key: 'origine', label: 'Choisi par', type: 'status' },
      { key: 'raison', label: 'Raison' },
      { key: 'patientId', label: 'Patient', type: 'person' },
      { key: 'statut', label: 'Statut', type: 'status' },
      { key: 'decidePar', label: 'Décidé par', type: 'person' },
      { key: 'resultat', label: 'Résultat' },
    ],
  },
  {
    key: 'messages-patients', title: 'Messages aux patients', service: 'coordination-intelligente', path: '/api/notifications',
    description: 'Écrits quand une prothèse est prête, ou quand une proposition est approuvée.',
    empty: 'Aucun message.',
    columns: [
      { key: 'creeLe', label: 'Date', type: 'datetime' },
      { key: 'patientId', label: 'Patient', type: 'person' },
      { key: 'sujet', label: 'Sujet' },
      { key: 'contenu', label: 'Message' },
      { key: 'statut', label: 'Envoi', type: 'status' },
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
