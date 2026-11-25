import { ChangeDetectionStrategy, Component, signal } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { NUANCES } from '../../core/statuts/nuances';
import { ActionUi } from '../../shared/ui/action-ui';
import { AideContextuelleComponent } from '../../shared/ui/aide-contextuelle.component';
import { CarteObjetComponent } from '../../shared/ui/carte-objet.component';
import { EtapeUi, EtapesComponent } from '../../shared/ui/etapes.component';
import { EtatVideComponent } from '../../shared/ui/etat-vide.component';
import { MessageDeblocageComponent } from '../../shared/ui/message-deblocage.component';
import { ProchaineActionComponent } from '../../shared/ui/prochaine-action.component';
import { StatutBadgeComponent } from '../../shared/ui/statut-badge.component';
import { TitrePageComponent } from '../../shared/ui/titre-page.component';
import { EXEMPLES } from './catalogue-exemples';

/** Notions du glossaire (une forme par notion, U1b.6) : la liste est contrôlée par le test garde-fous/glossaire. */
const NOTIONS = ['pec', 'seance', 'accord', 'confirmee', 'deposee', 'horsAccord', 'sansAccord', 'auDelaAccord', 'horsCnam', 'factureCnam', 'facturePatient', 'recu', 'avoir', 'encaissement'] as const;

/** Droit que personne n'a : montre le texte « À faire par le kiné : ... » quelle que soit la session. */
const DROIT_ABSENT = 'CATALOGUE_DROIT_ABSENT';

/**
 * Catalogue `/ui` (U1b.8) : tous les composants communs dans leurs nuances et états, avec un exemple d'usage. Route paresseuse, absente en production
 * (`catalogueGuard`). C'est la documentation des tranches suivantes et de S7a : un écran appelle ces composants, il ne les réinvente pas.
 */
@Component({
  selector: 'app-catalogue',
  imports: [TranslatePipe, TitrePageComponent, StatutBadgeComponent, ProchaineActionComponent, EtapesComponent, MessageDeblocageComponent, EtatVideComponent, AideContextuelleComponent, CarteObjetComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="catalogue" data-testid="catalogue">
      <app-titre-page titreCle="ui.catalogue.titre" />
      <p class="intro">{{ 'ui.catalogue.sousTitre' | translate }}</p>
      <p>{{ 'ui.catalogue.intro' | translate }}</p>
      <p class="retour" role="status" aria-live="polite" data-testid="catalogue-derniere-action">
        {{ (derniere() ? 'ui.catalogue.declenche' : 'ui.catalogue.aucuneAction') | translate: { id: derniere() } }}
      </p>

      <section class="section" data-testid="catalogue-nuances" aria-labelledby="cat-nuances">
        <h2 id="cat-nuances">{{ 'ui.catalogue.nuances.titre' | translate }}</h2>
        <p>{{ 'ui.catalogue.nuances.texte' | translate }}</p>
        <div class="rangee">
          @for (n of nuances; track n) {
            <app-statut-badge [libelleCle]="'ui.catalogue.nuances.' + n" [nuance]="n" [code]="'CATALOGUE_' + n.toUpperCase()" />
          }
          <app-statut-badge libelleCle="ui.comptage.seanceRestante.une" [parametres]="{ n: 0 }" nuance="attention" code="CATALOGUE_RESTANTE_ZERO" />
        </div>
        <pre class="exemple" data-testid="catalogue-exemple-nuances">{{ exemples['nuances'] }}</pre>
      </section>

      <section class="section" data-testid="catalogue-prochaine-action" aria-labelledby="cat-pa">
        <h2 id="cat-pa">{{ 'ui.catalogue.prochaineAction.titre' | translate }}</h2>
        <p>{{ 'ui.catalogue.prochaineAction.texte' | translate }}</p>
        <h3>{{ 'ui.catalogue.prochaineAction.avecDroit' | translate }}</h3>
        <div class="demo" data-testid="catalogue-pa-droit"><app-prochaine-action [principale]="marquerFaite" [secondaires]="secondaires" /></div>
        <h3>{{ 'ui.catalogue.prochaineAction.sansDroit' | translate }}</h3>
        <div class="demo" data-testid="catalogue-pa-sans-droit"><app-prochaine-action [principale]="validerSansDroit" /></div>
        <div class="demo" data-testid="catalogue-pa-desactivee"><app-prochaine-action [principale]="rouvrirDesactivee" /></div>
        <pre class="exemple" data-testid="catalogue-exemple-prochaine-action">{{ exemples['prochaine-action'] }}</pre>
      </section>

      <section class="section" data-testid="catalogue-etapes" aria-labelledby="cat-etapes">
        <h2 id="cat-etapes">{{ 'ui.catalogue.etapes.titre' | translate }}</h2>
        <p>{{ 'ui.catalogue.etapes.texte' | translate }}</p>
        <h3>{{ 'ui.catalogue.etapes.quatre' | translate }}</h3>
        <div class="demo"><app-etapes [etapes]="quatreEtapes" /></div>
        <h3>{{ 'ui.catalogue.etapes.cinq' | translate }}</h3>
        <div class="demo"><app-etapes [etapes]="cinqEtapes" /></div>
        <h3>{{ 'ui.catalogue.etapes.bloque' | translate }}</h3>
        <div class="demo"><app-etapes [etapes]="etapesBloquees" /></div>
        <pre class="exemple" data-testid="catalogue-exemple-etapes">{{ exemples['etapes'] }}</pre>
      </section>

      <section class="section" data-testid="catalogue-deblocage" aria-labelledby="cat-deblocage">
        <h2 id="cat-deblocage">{{ 'ui.catalogue.deblocage.titre' | translate }}</h2>
        <p>{{ 'ui.catalogue.deblocage.texte' | translate }}</p>
        <h3>{{ 'ui.catalogue.deblocage.kine' | translate }}</h3>
        <app-message-deblocage code="SEANCE_FACTUREE" role="KINE" [contexte]="{ cheminLien: '/ui' }" [focus]="false" testid="catalogue-deblocage-kine" />
        <h3>{{ 'ui.catalogue.deblocage.secretaire' | translate }}</h3>
        <app-message-deblocage code="SEANCE_FACTUREE" role="SECRETAIRE" [focus]="false" testid="catalogue-deblocage-secretaire" />
        <h3>{{ 'ui.catalogue.deblocage.sansIssue' | translate }}</h3>
        <app-message-deblocage code="PEC_VERROUILLEE" role="KINE" [focus]="false" testid="catalogue-deblocage-sans-issue" />
        <pre class="exemple" data-testid="catalogue-exemple-deblocage">{{ exemples['deblocage'] }}</pre>
      </section>

      <section class="section" data-testid="catalogue-etat-vide" aria-labelledby="cat-vide">
        <h2 id="cat-vide">{{ 'ui.catalogue.etatVide.titre' | translate }}</h2>
        <p>{{ 'ui.catalogue.etatVide.texte' | translate }}</p>
        <h3>{{ 'ui.catalogue.etatVide.avecAction' | translate }}</h3>
        <div class="demo" data-testid="catalogue-vide-action"><app-etat-vide titreCle="ui.catalogue.etatVide.videTitre" texteCle="ui.catalogue.etatVide.videTexte" [action]="ajouter" /></div>
        <h3>{{ 'ui.catalogue.etatVide.sansDroit' | translate }}</h3>
        <div class="demo" data-testid="catalogue-vide-sans-droit"><app-etat-vide titreCle="ui.catalogue.etatVide.videTitre" texteCle="ui.catalogue.etatVide.videTexte" [action]="ajouterSansDroit" /></div>
        <h3>{{ 'ui.catalogue.etatVide.positif' | translate }}</h3>
        <div class="demo" data-testid="catalogue-vide-positif"><app-etat-vide titreCle="ui.catalogue.etatVide.positifTitre" texteCle="ui.catalogue.etatVide.positifTexte" positif /></div>
        <pre class="exemple" data-testid="catalogue-exemple-etat-vide">{{ exemples['etat-vide'] }}</pre>
      </section>

      <section class="section" data-testid="catalogue-aide" aria-labelledby="cat-aide">
        <h2 id="cat-aide">{{ 'ui.catalogue.aide.titre' | translate }}</h2>
        <p>{{ 'ui.catalogue.aide.texte' | translate }}</p>
        <p class="rangee">{{ 'glossaire.pec.libelle' | translate }} <app-aide-contextuelle terme="pec" /> {{ 'glossaire.accord.libelle' | translate }} <app-aide-contextuelle terme="accord" /></p>
        <pre class="exemple" data-testid="catalogue-exemple-aide">{{ exemples['aide'] }}</pre>
      </section>

      <section class="section" data-testid="catalogue-mise" aria-labelledby="cat-mise">
        <h2 id="cat-mise">{{ 'ui.catalogue.mise.titre' | translate }}</h2>
        <p>{{ 'ui.catalogue.mise.texte' | translate }}</p>
        <app-carte-objet [titre]="'ui.catalogue.demo.patient' | translate" statutLibelleCle="ui.catalogue.nuances.cours" statutNuance="cours" statutCode="CATALOGUE_CARTE"
          [principale]="nouvelleSeance" [secondaires]="secondaires">
          <p>{{ 'ui.catalogue.demo.seance' | translate }} : {{ 'ui.catalogue.mise.corps' | translate }}</p>
        </app-carte-objet>
        <h3>{{ 'ui.catalogue.mise.attenuee' | translate }}</h3>
        <app-carte-objet [titre]="'ui.catalogue.demo.patient' | translate" statutLibelleCle="ui.catalogue.prochaineAction.annule" statutNuance="neutre" statutCode="CATALOGUE_ANNULEE" attenuee />
        <pre class="exemple" data-testid="catalogue-exemple-mise">{{ exemples['mise'] }}</pre>
      </section>

      <section class="section" data-testid="catalogue-glossaire" aria-labelledby="cat-glossaire">
        <h2 id="cat-glossaire">{{ 'ui.catalogue.glossaire.titre' | translate }}</h2>
        <p>{{ 'ui.catalogue.glossaire.texte' | translate }}</p>
        <dl>
          @for (n of notions; track n) {
            <dt>{{ 'glossaire.' + n + '.libelle' | translate }}</dt>
            <dd>{{ 'glossaire.' + n + '.definition' | translate }}</dd>
          }
        </dl>
        <pre class="exemple" data-testid="catalogue-exemple-glossaire">{{ exemples['glossaire'] }}</pre>
      </section>
    </div>
  `,
  styles: `
    :host { display: block; }
    .catalogue { display: flex; flex-direction: column; gap: var(--kine-espace-4); padding: var(--kine-espace-4); max-inline-size: 60rem; margin-inline: auto; min-inline-size: 0; }
    .catalogue p { margin: 0; }
    .intro { color: var(--kine-texte-secondaire); }
    .retour { position: sticky; inset-block-start: 0; z-index: 1; padding: var(--kine-espace-2) var(--kine-espace-3); border: 1px solid var(--kine-cours-bord); border-radius: var(--kine-rayon); background: var(--kine-cours-fond); color: var(--kine-cours-texte); font-size: var(--kine-texte-petit); font-weight: 600; }
    .section { display: flex; flex-direction: column; gap: var(--kine-espace-3); padding-block-start: var(--kine-espace-4); border-block-start: 2px solid var(--kine-separateur); }
    h2 { margin: 0; font-size: var(--kine-titre-section); }
    h3 { margin: 0; font-size: var(--kine-texte-corps); }
    .rangee { display: flex; flex-wrap: wrap; align-items: center; gap: var(--kine-espace-2); }
    .demo { padding: var(--kine-espace-3); border: 1px dashed var(--kine-bord); border-radius: var(--kine-rayon); background: var(--kine-surface); }
    .exemple { margin: 0; padding: var(--kine-espace-3); background: var(--kine-neutre-fond); color: var(--kine-neutre-texte); border-radius: var(--kine-rayon); font-size: var(--kine-texte-petit); white-space: pre-wrap; overflow-wrap: anywhere; }
    dl { margin: 0; display: grid; gap: var(--kine-espace-1); }
    dt { font-weight: 700; margin-block-start: var(--kine-espace-2); }
    dd { margin: 0; color: var(--kine-texte-secondaire); }
  `,
})
export class CatalogueComponent {
  protected readonly nuances = NUANCES;
  protected readonly notions = NOTIONS;
  protected readonly exemples = EXEMPLES;
  /** Retour visible pour la démonstration : identifiant de la dernière action cliquée. */
  protected readonly derniere = signal<string | null>(null);

  private action(id: string, libelleCle: string, extra: Partial<ActionUi> = {}): ActionUi {
    return { id, libelleCle, testid: `catalogue-act-${id}`, declencher: () => this.derniere.set(id), ...extra };
  }

  protected readonly marquerFaite = this.action('marquer-faite', 'ui.catalogue.prochaineAction.principale');
  protected readonly secondaires = [
    this.action('absent', 'ui.catalogue.prochaineAction.absent'),
    this.action('annule', 'ui.catalogue.prochaineAction.annule'),
    this.action('deplacer', 'ui.catalogue.prochaineAction.deplacer'),
  ];
  protected readonly validerSansDroit = this.action('valider', 'ui.catalogue.prochaineAction.valider', { permission: DROIT_ABSENT, roleLibelleCle: 'ui.catalogue.prochaineAction.validerRole' });
  protected readonly rouvrirDesactivee = this.action('rouvrir', 'ui.catalogue.prochaineAction.desactivee', { desactivee: true, raisonCle: 'ui.catalogue.prochaineAction.raison' });
  protected readonly ajouter = this.action('ajouter', 'ui.catalogue.etatVide.videAction');
  protected readonly ajouterSansDroit = this.action('ajouter-sans-droit', 'ui.catalogue.etatVide.videAction', { permission: DROIT_ABSENT });
  protected readonly nouvelleSeance = this.action('nouvelle-seance', 'ui.catalogue.mise.action');

  private etape(code: string, libelleCle: string, etat: EtapeUi['etat'], detailCle?: string): EtapeUi {
    return { code, libelleCle: `ui.catalogue.etapes.${libelleCle}`, etat, ...(detailCle ? { detailCle: `ui.catalogue.etapes.${detailCle}` } : {}) };
  }

  protected readonly quatreEtapes: EtapeUi[] = [
    this.etape('dossier', 'dossier', 'fait'),
    this.etape('accord', 'accord', 'attente', 'attendu'),
    this.etape('seances', 'seances', 'a_venir'),
    this.etape('facture', 'facture', 'a_venir'),
  ];
  protected readonly cinqEtapes: EtapeUi[] = [
    this.etape('dossier', 'dossier', 'fait'),
    this.etape('accord', 'accord', 'fait'),
    this.etape('seances', 'seances', 'en_cours'),
    this.etape('facture', 'facture', 'a_venir'),
    this.etape('declaration', 'declaration', 'a_venir'),
  ];
  protected readonly etapesBloquees: EtapeUi[] = [
    this.etape('dossier', 'dossier', 'fait'),
    this.etape('accord', 'accord', 'bloque', 'refus'),
    this.etape('seances', 'seances', 'a_venir'),
    this.etape('facture', 'facture', 'a_venir'),
  ];
}
