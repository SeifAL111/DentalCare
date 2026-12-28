export type StatutAllergies = 'NON_RENSEIGNE' | 'AUCUNE_CONNUE' | 'RENSEIGNEES';
export type CategorieAllergie = 'MEDICAMENT' | 'MATERIAU' | 'ALIMENT' | 'AUTRE';
export type Severite = 'LEGERE' | 'MODEREE' | 'SEVERE' | 'ANAPHYLAXIE';
export type TypeAntecedent =
  'MEDICAL' | 'CHIRURGICAL' | 'FAMILIAL' | 'TRAITEMENT_EN_COURS' | 'HABITUDE_DE_VIE';

export interface Dossier {
  id: number;
  patientId: string;
  creeLe: string;
  misAJourLe: string;
  statutAllergies: StatutAllergies;
  groupeSanguin: string | null;
  medecinTraitant: string | null;
  contactUrgenceNom: string | null;
  contactUrgenceTelephone: string | null;
  observations: string | null;
  version: number;
}

export interface Allergie {
  id: number;
  substance: string;
  categorie: CategorieAllergie;
  severite: Severite;
  reaction: string | null;
  declareeLe: string | null;
}

export interface Antecedent {
  id: number;
  type: TypeAntecedent;
  description: string;
  facteurRisque: string | null;
  dateDebut: string | null;
  actif: boolean;
}

export interface Consentement {
  id: number;
  typeActe: string;
  signataire: string;
  praticienId: string;
  texteInforme: string;
  signeLe: string;
  expireLe: string;
  statut: 'SIGNE' | 'REVOQUE' | 'EXPIRE';
}

export interface DossierDetail extends Dossier {
  allergies: Allergie[];
  antecedents: Antecedent[];
  consentements: Consentement[];
}

export interface PageDossiers {
  contenu: Dossier[];
  page: number;
  taille: number;
  totalElements: number;
  totalPages: number;
}

export interface FacteursRisque {
  niveauGlobal: 'VERT' | 'ORANGE' | 'ROUGE';
  protocoleRenforce: boolean;
  facteurs: { code: string; libelle: string; niveau: string; impact: string }[];
  allergiesGraves: string[];
}

export interface VerificationMedicament {
  medicament: string;
  niveau: string;
  raisons: { type: string; niveau: string; detail: string }[];
}

export interface AccesDossier {
  id: number;
  praticienId: string;
  accedeLe: string;
  portee: string;
}
