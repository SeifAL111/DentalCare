import { formatDate } from '@angular/common';

export type Tone = 'neutral' | 'info' | 'success' | 'warning' | 'danger';

/** Libellé français et couleur de chaque statut renvoyé par les microservices. */
const STATUTS: Record<string, [label: string, tone: Tone]> = {
  // Plan de traitement
  BROUILLON: ['Brouillon', 'neutral'],
  PROPOSE: ['Proposé', 'info'],
  ACCEPTE: ['Accepté', 'success'],
  EN_COURS: ['En cours', 'info'],
  TERMINE: ['Terminé', 'success'],
  ABANDONNE: ['Abandonné', 'neutral'],
  // Étapes
  PLANIFIEE: ['Planifiée', 'neutral'],
  EN_ATTENTE_CICATRISATION: ['Cicatrisation', 'warning'],
  REALISEE: ['Réalisée', 'success'],
  ANNULEE: ['Annulée', 'neutral'],
  // Échéances
  A_REGLER: ['À régler', 'warning'],
  REGLEE: ['Réglée', 'success'],
  // Rendez-vous
  CONFIRME: ['Confirmé', 'success'],
  DEPLACE: ['Déplacé', 'neutral'],
  ANNULE: ['Annulé', 'neutral'],
  ABSENT: ['Absent', 'warning'],
  // Dossier médical (allergies)
  RENSEIGNEES: ['Allergies connues', 'warning'],
  AUCUNE_CONNUE: ['Aucune allergie', 'success'],
  NON_RENSEIGNE: ['À renseigner', 'neutral'],
  // Suivi, prothèses, propositions
  ACTIF: ['Actif', 'info'],
  EN_ALERTE: ['En alerte', 'danger'],
  PRIS_EN_CHARGE: ['Pris en charge', 'warning'],
  SIGNE: ['Signé', 'success'],
  REVOQUE: ['Révoqué', 'danger'],
  EXPIRE: ['Expiré', 'warning'],
  CLOTURE: ['Clôturé', 'neutral'],
  SANS_REPONSE: ['Sans réponse', 'warning'],
  // Laboratoires et commandes de prothèse
  EN_SERVICE: ['En service', 'success'],
  SUSPENDU: ['Suspendu', 'warning'],
  ACCEPTEE: ['Acceptée', 'info'],
  EN_FABRICATION: ['En fabrication', 'info'],
  CONTROLE: ['Contrôle', 'info'],
  PRETE: ['Prête', 'success'],
  LIVREE: ['Livrée', 'success'],
  POSEE: ['Posée', 'success'],
  RETOUCHE: ['Retouche', 'warning'],
  // Signalements d'une ligne (Column.badge)
  URGENT: ['Urgent', 'danger'],
  PROTHESE_PRETE: ['Prothèse prête', 'success'],
  EN_ATTENTE: ['En attente', 'warning'],
  APPROUVEE: ['Approuvée', 'success'],
  REFUSEE: ['Refusée', 'danger'],
  REJETEE: ['Refusée', 'danger'],
  // Messages aux patients : rien n'est « envoyé » si aucun e-mail n'est parti
  DANS_APPLICATION: ['E-mail non envoyé', 'neutral'],
  EMAIL_ENVOYE: ['Envoyé par e-mail', 'success'],
  EMAIL_ECHEC: ['Échec de l’e-mail', 'danger'],
  // Qui a choisi l'action proposée
  IA: ['IA', 'info'],
  REGLE: ['Règle fixe', 'neutral'],
};

export function statutLabel(value: string): string {
  return STATUTS[value]?.[0] ?? codeLabel(value);
}

export function statutTone(value: string): Tone {
  return STATUTS[value]?.[1] ?? 'neutral';
}

/** Les codes n'ont pas d'accents : on les remet pour l'affichage. */
const ACCENTS: Record<string, string> = {
  devit: 'dévitalisation',
  devitalisation: 'dévitalisation',
  detartrage: 'détartrage',
  hygiene: 'hygiène',
  prothese: 'prothèse',
  ajoute: 'ajouté',
  medicament: 'médicament',
  creee: 'créée',
  approuvee: 'approuvée',
  refusee: 'refusée',
  rejetee: 'refusée',
  prete: 'prête',
  creneau: 'créneau',
  libere: 'libéré',
  suspectee: 'suspectée',
  reponse: 'réponse',
};

/** POSE_COURONNE → « Pose couronne » */
export function codeLabel(code: string): string {
  const text = code
    .toLowerCase()
    .split('_')
    .map((word) => ACCENTS[word] ?? word)
    .join(' ');
  return text.charAt(0).toUpperCase() + text.slice(1);
}

/** patient-elodie-mercier → « Elodie Mercier », PRAT-001 → « Praticien 1 ». Le reste est affiché tel quel. */
export function personName(id: string): string {
  const praticien = /^PRAT-0*(\d+)$/.exec(id);
  if (praticien) {
    return `Praticien ${praticien[1]}`;
  }
  if (id === 'systeme') {
    return 'Système';
  }
  const match = /^(?:patient|praticien)-([a-z-]+)$/.exec(id);
  return match
    ? match[1]
        .split('-')
        .map((word) => word.charAt(0).toUpperCase() + word.slice(1))
        .join(' ')
    : id;
}

export type CellType = 'text' | 'person' | 'code' | 'date' | 'datetime' | 'days' | 'count';

/** Texte d'une cellule de tableau ; « – » si la valeur est absente. */
export function formatCell(value: unknown, type: CellType = 'text'): string {
  if (value === null || value === undefined || value === '') {
    return '–';
  }
  if (Array.isArray(value)) {
    return type === 'days' ? value.map((d) => `J+${d}`).join(', ') : String(value.length);
  }
  if (typeof value === 'boolean') {
    return value ? 'Oui' : 'Non';
  }
  if (typeof value === 'object') {
    const named = value as { nom?: string; libelle?: string; id?: unknown };
    return named.nom ?? named.libelle ?? String(named.id ?? '–');
  }
  const text = String(value);
  switch (type) {
    case 'person':
      return personName(text);
    case 'code':
      return codeLabel(text);
    case 'date':
      return formatDate(text, 'd MMM yyyy', 'fr');
    case 'datetime':
      return formatDate(text, 'd MMM yyyy, HH:mm', 'fr');
    default:
      return text;
  }
}
