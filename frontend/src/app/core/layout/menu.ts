import { Permission } from '../api/models';
import { NomIcone } from '../../shared/ui/icones';

/** `principale` : onglet de la barre basse mobile ; `plus` : feuille « Plus ». En mode bureau, toutes les entrées sont dans la barre haute. */
export type ZoneMenu = 'principale' | 'plus';

export interface EntreeMenu {
  chemin: string;
  cle: string;
  permission: Permission;
  testid: string;
  zone: ZoneMenu;
  icone: NomIcone;
  /** Pastille de comptage (S7a) : `aDeclarer` = nombre de factures en alerte. Le comptage n'est demandé que si la permission de l'entrée est présente. */
  pastille?: 'aDeclarer';
}

export const MENU: EntreeMenu[] = [
  { chemin: '/agenda', cle: 'menu.agenda', permission: 'AGENDA_LIRE', testid: 'menu-agenda', zone: 'principale', icone: 'agenda' },
  { chemin: '/patients', cle: 'menu.patients', permission: 'PATIENT_LIRE', testid: 'menu-patients', zone: 'principale', icone: 'patients' },
  { chemin: '/caisse', cle: 'menu.caisse', permission: 'ENCAISSER', testid: 'menu-caisse', zone: 'principale', icone: 'piece' },
  { chemin: '/impayes', cle: 'menu.impayes', permission: 'ENCAISSER', testid: 'menu-impayes', zone: 'plus', icone: 'impayes' },
  { chemin: '/declarations', cle: 'menu.declarations', permission: 'DECLARATION_GERER', testid: 'menu-declarations', zone: 'plus', icone: 'journal', pastille: 'aDeclarer' },
  { chemin: '/utilisateurs', cle: 'menu.utilisateurs', permission: 'UTILISATEUR_GERER', testid: 'menu-utilisateurs', zone: 'plus', icone: 'patients' },
  { chemin: '/audit', cle: 'menu.audit', permission: 'AUDIT_LIRE', testid: 'menu-audit', zone: 'plus', icone: 'journal' },
  { chemin: '/parametres', cle: 'menu.parametres', permission: 'CABINET_PARAMETRER', testid: 'menu-parametres', zone: 'plus', icone: 'parametres' },
];
