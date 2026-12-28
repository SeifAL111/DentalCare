import { IconName } from '../shared/components/icons';

export type Role = 'DENTISTE' | 'PATIENT' | 'SECRETAIRE' | 'LABORATOIRE' | 'ADMIN';

export interface NavItem {
  path: string;
  libelle: string;
  icon: IconName;
  groupe: 'soins' | 'gestion';
  roles: Role[];
}

const TOUS: Role[] = ['DENTISTE', 'PATIENT', 'SECRETAIRE', 'LABORATOIRE', 'ADMIN'];
const EQUIPE: Role[] = ['ADMIN', 'DENTISTE', 'SECRETAIRE'];

/** Follows the rules of the gateway and the services: a page is listed when its reads are allowed. */
export const NAVIGATION: NavItem[] = [
  {
    path: '/',
    libelle: 'Tableau de bord',
    icon: 'layout-dashboard',
    groupe: 'soins',
    roles: TOUS,
  },
  {
    path: '/dossiers',
    libelle: 'Dossiers médicaux',
    icon: 'folder-heart',
    groupe: 'soins',
    roles: EQUIPE,
  },
  {
    path: '/plans',
    libelle: 'Plans & devis',
    icon: 'clipboard-list',
    groupe: 'soins',
    roles: [...EQUIPE, 'PATIENT'],
  },
  {
    path: '/agenda',
    libelle: 'Agenda clinique',
    icon: 'calendar-days',
    groupe: 'soins',
    roles: [...EQUIPE, 'PATIENT'],
  },
  {
    path: '/odontogramme',
    libelle: 'Odontogramme & actes',
    icon: 'tooth',
    groupe: 'soins',
    roles: EQUIPE,
  },
  {
    path: '/laboratoire',
    libelle: 'Laboratoire & prothèses',
    icon: 'flask-conical',
    groupe: 'soins',
    roles: [...EQUIPE, 'LABORATOIRE'],
  },
  {
    path: '/suivi',
    libelle: 'Suivi post-opératoire',
    icon: 'heart-pulse',
    groupe: 'soins',
    roles: EQUIPE,
  },
  {
    path: '/coordination',
    libelle: 'Centre de coordination',
    icon: 'sparkles',
    groupe: 'soins',
    roles: EQUIPE,
  },
  {
    path: '/notifications',
    libelle: 'Notifications',
    icon: 'bell',
    groupe: 'gestion',
    roles: TOUS,
  },
  { path: '/parametres', libelle: 'Paramètres', icon: 'settings', groupe: 'gestion', roles: TOUS },
];

export function peutAcceder(role: Role, path: string): boolean {
  return NAVIGATION.some((item) => item.path === path && item.roles.includes(role));
}
