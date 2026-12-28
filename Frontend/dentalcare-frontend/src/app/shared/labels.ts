/** French labels for the codes returned by the services. */
export const LIBELLES: Record<string, string> = {
  // Actes
  CONSULTATION: 'Consultation',
  URGENCE: 'Urgence',
  BILAN_PARODONTAL: 'Bilan parodontal',
  DIAGNOSTIC_CARIE: 'Diagnostic de carie',
  CARIE_DIAGNOSTIQUEE: 'Carie diagnostiquée',
  DETARTRAGE: 'Détartrage',
  SOIN_CARIE: 'Soin de carie',
  OBTURATION: 'Obturation',
  DEVIT: 'Dévitalisation',
  DEVITALISATION: 'Dévitalisation',
  SURFACAGE: 'Surfaçage',
  EXTRACTION: 'Extraction',
  EMPREINTE: 'Empreinte',
  IMPLANT: 'Implant',
  POSE_IMPLANT: 'Pose d’implant',
  POSE_COURONNE: 'Pose de couronne',
  GREFFE_GINGIVALE: 'Greffe gingivale',
  CORRECTION: 'Correction',
  // Dents
  SAINE: 'Saine',
  CARIEE: 'Cariée',
  OBTUREE: 'Obturée',
  ABSENTE: 'Absente',
  COURONNE: 'Couronne',
  // Plans et étapes
  BROUILLON: 'Brouillon',
  PROPOSE: 'Proposé',
  ACCEPTE: 'Accepté',
  EN_COURS: 'En cours',
  TERMINE: 'Terminé',
  ABANDONNE: 'Abandonné',
  PLANIFIEE: 'Planifiée',
  EN_ATTENTE_CICATRISATION: 'Cicatrisation',
  REALISEE: 'Réalisée',
  ANNULEE: 'Annulée',
  A_REGLER: 'À régler',
  REGLEE: 'Réglée',
  // Rendez-vous, liste d'attente
  CONFIRME: 'Confirmé',
  DEPLACE: 'Déplacé',
  ANNULE: 'Annulé',
  ABSENT: 'Absent',
  EN_ATTENTE: 'En attente',
  // Laboratoire
  ACCEPTEE: 'Acceptée',
  EN_FABRICATION: 'En fabrication',
  CONTROLE: 'Contrôle',
  PRETE: 'Prête',
  LIVREE: 'Livrée',
  POSEE: 'Posée',
  RETOUCHE: 'Retouche',
  EN_RETARD: 'En retard',
  EN_SERVICE: 'En service',
  SUSPENDU: 'Suspendu',
  PROTHESE_PRETE: 'Prothèse prête',
  PROTHESE_EN_RETARD: 'Prothèse en retard',
  // Suivi
  ACTIF: 'Actif',
  EN_ALERTE: 'En alerte',
  PRIS_EN_CHARGE: 'Pris en charge',
  CLOTURE: 'Clôturé',
  SANS_REPONSE: 'Sans réponse',
  // Coordination
  APPROUVEE: 'Approuvée',
  REJETEE: 'Rejetée',
  PROPOSITION_CREEE: 'Proposition créée',
  PROPOSITION_APPROUVEE: 'Proposition approuvée',
  PROPOSITION_REJETEE: 'Proposition rejetée',
  MESSAGE_AJOUTE: 'Message ajouté',
  CRENEAU_LIBERE: 'Créneau libéré',
  COMPLICATION_SUSPECTEE: 'Complication suspectée',
  PATIENT_SANS_REPONSE: 'Patient sans réponse',
  RAPPEL_CONTROLE: 'Rappel de contrôle',
  IA: 'Choisi par l’IA',
  REGLE: 'Règle fixe',
  DANS_APPLICATION: 'E-mail non envoyé',
  EMAIL_ENVOYE: 'Envoyé par e-mail',
  EMAIL_ECHEC: 'Échec de l’e-mail',
  // Dossier médical
  NON_RENSEIGNE: 'Non renseignées',
  AUCUNE_CONNUE: 'Aucune connue',
  RENSEIGNEES: 'Allergies signalées',
  MEDICAMENT: 'Médicament',
  MATERIAU: 'Matériau',
  ALIMENT: 'Aliment',
  AUTRE: 'Autre',
  LEGERE: 'Légère',
  MODEREE: 'Modérée',
  SEVERE: 'Sévère',
  ANAPHYLAXIE: 'Anaphylaxie',
  MEDICAL: 'Médical',
  CHIRURGICAL: 'Chirurgical',
  FAMILIAL: 'Familial',
  TRAITEMENT_EN_COURS: 'Traitement en cours',
  HABITUDE_DE_VIE: 'Habitude de vie',
  SIGNE: 'Signé',
  REVOQUE: 'Révoqué',
  EXPIRE: 'Expiré',
  VERT: 'Risque faible',
  ORANGE: 'Risque modéré',
  ROUGE: 'Risque élevé',
  AVERTISSEMENT: 'Avertissement',
  BLOQUANT: 'Contre-indiqué',
  // Jours
  MONDAY: 'Lundi',
  TUESDAY: 'Mardi',
  WEDNESDAY: 'Mercredi',
  THURSDAY: 'Jeudi',
  FRIDAY: 'Vendredi',
  SATURDAY: 'Samedi',
  SUNDAY: 'Dimanche',
};

export type Ton = 'success' | 'warning' | 'danger' | 'neutral' | '';

const TONS: Record<Exclude<Ton, ''>, string[]> = {
  success: [
    'ACCEPTE',
    'TERMINE',
    'REALISEE',
    'CONFIRME',
    'PRETE',
    'LIVREE',
    'POSEE',
    'CLOTURE',
    'APPROUVEE',
    'AUCUNE_CONNUE',
    'SIGNE',
    'VERT',
    'EN_SERVICE',
    'REGLEE',
    'EMAIL_ENVOYE',
    'PROTHESE_PRETE',
  ],
  warning: [
    'PROPOSE',
    'EN_ATTENTE',
    'EN_ATTENTE_CICATRISATION',
    'RETOUCHE',
    'SANS_REPONSE',
    'PRIS_EN_CHARGE',
    'SUSPENDU',
    'A_REGLER',
    'NON_RENSEIGNE',
    'ORANGE',
    'MODEREE',
    'AVERTISSEMENT',
  ],
  danger: [
    'EN_RETARD',
    'EN_ALERTE',
    'REJETEE',
    'RENSEIGNEES',
    'ROUGE',
    'SEVERE',
    'ANAPHYLAXIE',
    'BLOQUANT',
    'URGENCE',
    'EMAIL_ECHEC',
  ],
  neutral: [
    'BROUILLON',
    'ABANDONNE',
    'ANNULE',
    'ANNULEE',
    'DEPLACE',
    'ABSENT',
    'EXPIRE',
    'REVOQUE',
    'REGLE',
    'DANS_APPLICATION',
  ],
};

export function tonDe(code: string): Ton {
  const trouve = Object.entries(TONS).find(([, codes]) => codes.includes(code));
  return (trouve?.[0] as Ton | undefined) ?? '';
}

/** `EN_COURS` → `En cours`, for codes that have no label yet. */
export function libelle(code: string | null | undefined): string {
  if (!code) {
    return '';
  }
  const texte = code.replaceAll('_', ' ').toLowerCase();
  return LIBELLES[code] ?? texte.charAt(0).toUpperCase() + texte.slice(1);
}

/** Ids carry no accents, so the names that need one are listed here. */
const NOMS_ACCENTUES: Record<string, string> = {
  'patient-elodie-mercier': 'Élodie Mercier',
};

/** `patient-camille-dubois` → `Camille Dubois`, `praticien-moreau` → `Dr Moreau`. */
export function nomPersonne(id: string | null | undefined): string {
  if (!id) {
    return 'Non renseigné';
  }
  if (id === 'systeme') {
    return 'Système';
  }
  const praticien = /^PRAT-0*(\d+)$/.exec(id);
  if (praticien) {
    return `Praticien ${praticien[1]}`;
  }
  const trouve = /^(patient|praticien)-(.+)$/.exec(id);
  if (!trouve) {
    return id;
  }
  const nom = trouve[2]
    .split('-')
    .map((mot) => mot.charAt(0).toUpperCase() + mot.slice(1))
    .join(' ');
  return NOMS_ACCENTUES[id] ?? (trouve[1] === 'praticien' ? `Dr ${nom}` : nom);
}

export function initiales(id: string | null | undefined): string {
  return nomPersonne(id)
    .replace(/^Dr /, '')
    .split(/[\s-]+/)
    .slice(0, 2)
    .map((mot) => mot.charAt(0).toUpperCase())
    .join('');
}
