/**
 * Table des états vides (S-UI-4a, U4a.5) : UNE ligne par liste. Chaque écran appelle `<app-etat-vide-liste code="...">` ; aucun écran n'écrit son propre texte vide.
 * Un titre, une à deux phrases qui expliquent à quoi sert la liste, une action principale (bouton si le droit est là, « À faire par le kiné » sinon) ;
 * variante positive sans bouton pour les impayés. S7a : les déclarations et les factures à déclarer (une ligne chacune).
 */
export const CODES_ETATS_VIDES = ['PATIENTS', 'AGENDA_SEMAINE', 'PEC_PATIENT', 'CAISSE_JOUR', 'IMPAYES', 'DECLARATIONS', 'A_DECLARER'] as const;
export type CodeEtatVide = (typeof CODES_ETATS_VIDES)[number];

export interface DefEtatVide {
  /** Identifiant de test HISTORIQUE du conteneur (les e2e existants le lisent) : jamais renommé. */
  testid: string;
  titreCle: string;
  texteCle: string;
  /** Ton rassurant, aucun bouton. */
  positif?: boolean;
  action?: {
    libelleCle: string;
    testid: string;
    /** Droit du bouton ; sans lui, « À faire par le kiné : <action> » (D-128). */
    permission: string;
    /** Écran ouvert par le bouton ; sans chemin, le composant émet `declencher` et l'écran agit (boîte de dialogue, route avec paramètre). */
    chemin?: string;
  };
}

export const ETATS_VIDES: Record<CodeEtatVide, DefEtatVide> = {
  PATIENTS: {
    testid: 'patients-vide', titreCle: 'patients.videTitre', texteCle: 'patients.videTexte',
    action: { libelleCle: 'patients.videAjouter', testid: 'patients-vide-ajouter', permission: 'PATIENT_ECRIRE', chemin: '/patients/nouveau' },
  },
  AGENDA_SEMAINE: {
    testid: 'agenda-vide', titreCle: 'agenda.videTitre', texteCle: 'agenda.vide',
    action: { libelleCle: 'agenda.videAction', testid: 'agenda-vide-planifier', permission: 'AGENDA_ECRIRE' },
  },
  PEC_PATIENT: {
    testid: 'pec-aucune', titreCle: 'pec.aucune', texteCle: 'pec.videTexte',
    action: { libelleCle: 'pec.creer', testid: 'pec-vide-creer', permission: 'PRISE_EN_CHARGE_ECRIRE' },
  },
  CAISSE_JOUR: {
    testid: 'caisse-vide', titreCle: 'caisse.vide', texteCle: 'caisse.videTexte',
    action: { libelleCle: 'caisse.videAction', testid: 'caisse-vide-agenda', permission: 'ENCAISSER', chemin: '/agenda' },
  },
  IMPAYES: { testid: 'impayes-vide', titreCle: 'impayes.vide', texteCle: 'impayes.videTexte', positif: true },
  DECLARATIONS: {
    testid: 'declarations-vide', titreCle: 'declaration.videTitre', texteCle: 'declaration.videTexte',
    action: { libelleCle: 'declaration.videAction', testid: 'declarations-vide-creer', permission: 'DECLARATION_GERER' },
  },
  A_DECLARER: {
    testid: 'a-declarer-vide', titreCle: 'declaration.aDeclarer.videTitre', texteCle: 'declaration.aDeclarer.videTexte',
    action: { libelleCle: 'declaration.aDeclarer.videAction', testid: 'a-declarer-vide-declarations', permission: 'DECLARATION_GERER', chemin: '/declarations' },
  },
};
