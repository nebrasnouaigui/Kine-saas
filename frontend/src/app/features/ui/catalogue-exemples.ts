/**
 * Exemples d'usage affichés par le catalogue (documentation à destination de S7a et des tranches suivantes).
 * Ce sont des extraits de CODE, pas des textes d'interface : ils ne passent pas par l'i18n.
 */
export const EXEMPLES: Readonly<Record<string, string>> = {
  nuances: `<app-statut-badge libelleCle="statut.PLANIFIE" nuance="neutre" code="PLANIFIE" />
<!-- nuance : neutre | cours | succes | attention | erreur ; icône par défaut = celle de la nuance -->`,
  'prochaine-action': `const marquer: ActionUi = { id: 'marquer-faite', libelleCle: 'statut.EFFECTUE', testid: "rdv-effectue-1", declencher: () => ... };
<app-prochaine-action [principale]="marquer" [secondaires]="[absent, annule]" />
// permission: 'X' sans le droit => « À faire par le kiné : ... » (roleLibelleCle)`,
  etapes: `const etapes: EtapeUi[] = [{ code: 'dossier', libelleCle: 'cle.libelle', etat: 'fait' }, { code: 'accord', libelleCle: 'cle.libelle', etat: 'attente' }];
<app-etapes [etapes]="etapes" />
// états : fait | en_cours | attente | bloque | a_venir ; une étape de plus = une entrée de plus`,
  deblocage: `<app-message-deblocage code="SEANCE_FACTUREE" [contexte]="{ cheminLien: '/factures/' + id }" testid="rdv-erreur-1" />
// textes : deblocage.<CODE>[.<RAISON>].quoi|comment|qui ; entrée dans core/erreurs/catalogue-deblocage.ts`,
  'etat-vide': `<app-etat-vide titreCle="cle.titre" texteCle="cle.texte" [action]="ajouterPatient" />
<app-etat-vide titreCle="cle.titre" texteCle="cle.texte" positif />`,
  aide: `PEC <app-aide-contextuelle terme="pec" />
// terme = clé de la section glossaire (glossaire.<terme>.libelle et .aide, 60 mots au plus)`,
  mise: `<app-titre-page titreCle="titre.agenda" [sousTitre]="date"><button actions ...>...</button></app-titre-page>
<app-carte-objet [titre]="patient" statutLibelleCle="statut.PLANIFIE" statutNuance="neutre" statutCode="PLANIFIE" [principale]="action" [secondaires]="autres">
  <p message>...</p>
</app-carte-objet>`,
  glossaire: `{{ 'glossaire.horsAccord.libelle' | translate }}  // une forme par notion
{{ cleComptage('cle.base', n) | translate: { n } }}  // 0 ou 1 : une ; 2 et plus : plusieurs`,
};
