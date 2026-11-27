import { Component, computed, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { ComptagePipe } from '../../core/i18n/comptage.pipe';
import { Compteurs } from '../../core/api/pec.models';
import { alerteDe } from './erreurs-pec';

/**
 * Compteurs d'une PEC, tels que calculés par le serveur (ADR-024) : faites, planifiées, restantes, à planifier (S4-3, S4-4), plus
 * l'alerte « N séances restantes » (S4-5). Accord en attente : « restantes » et « à planifier » sont absents et rien n'est recalculé.
 */
@Component({
  selector: 'app-pec-compteurs',
  imports: [ComptagePipe, TranslatePipe],
  template: `
    @let c = compteurs();
    <dl class="compteurs" [attr.data-testid]="prefixe() + '-compteurs'">
      <div><dt>{{ 'pec.compteur.prescrites' | translate }}</dt><dd [attr.data-testid]="prefixe() + '-prescrites'">{{ c.prescrites }}</dd></div>
      <div><dt>{{ 'pec.compteur.autorisees' | translate }}</dt><dd [attr.data-testid]="prefixe() + '-autorisees'">{{ c.autorisees }}</dd></div>
      <div><dt>{{ 'pec.compteur.faites' | translate }}</dt><dd [attr.data-testid]="prefixe() + '-faites'">{{ c.faites }}</dd></div>
      <div><dt>{{ 'pec.compteur.planifiees' | translate }}</dt><dd [attr.data-testid]="prefixe() + '-planifiees'">{{ c.planifiees }}</dd></div>
      <div>
        <dt>{{ 'pec.compteur.restantes' | translate }}</dt>
        <dd [attr.data-testid]="prefixe() + '-restantes'">{{ c.restantes ?? ('pec.compteur.attenteAccord' | translate) }}</dd>
      </div>
      @if (c.aPlanifier !== null && c.aPlanifier !== undefined) {
        <div><dt>{{ 'pec.compteur.aPlanifier' | translate }}</dt><dd [attr.data-testid]="prefixe() + '-aPlanifier'">{{ c.aPlanifier }}</dd></div>
      }
      @if (c.horsAccord > 0) {
        <div><dt>{{ 'pec.compteur.horsAccord' | translate }}</dt><dd [attr.data-testid]="prefixe() + '-horsAccord'">{{ c.horsAccord }}</dd></div>
      }
    </dl>
    @if (c.depassement > 0) {
      <p class="alerte" role="status" data-nuance="attention" [attr.data-testid]="prefixe() + '-depassement'">{{ ('pec.depassement' | comptage: c.depassement) | translate: { n: c.depassement } }}</p>
    }
    @if (alerte(); as a) {
      <p class="alerte" role="status" [attr.data-nuance]="a.n === 0 ? 'neutre' : 'attention'" [attr.data-testid]="prefixe() + '-alerte'">{{ a.cle | translate: { n: a.n } }}</p>
    }
  `,
  styles: `
    :host { display: block; }
    .compteurs { display: flex; flex-wrap: wrap; gap: 0.5rem 1.5rem; margin: 0; }
    .compteurs div { display: flex; flex-direction: column; min-inline-size: 5rem; }
    dt { font-size: 0.85rem; opacity: 0.8; }
    dd { margin: 0; font-size: 1.25rem; font-weight: 700; }
    /* D-C7, U3b.3 : « N séances restantes » (1 ou 2) est une alerte (Attention) ; « 0 séance restante » est l'état normal d'une PEC consommée : information NEUTRE. Jamais Erreur. */
    .alerte { margin: 0.5rem 0 0; padding: 0.4rem 0.75rem; border-inline-start: 4px solid var(--kine-attention-bord); background: var(--kine-attention-fond); color: var(--kine-attention-texte); font-weight: 600; }
    .alerte[data-nuance='neutre'] { border-inline-start-color: var(--kine-neutre-bord); background: var(--kine-neutre-fond); color: var(--kine-neutre-texte); }
  `,
})
export class PecCompteursComponent {
  readonly compteurs = input.required<Compteurs>();
  /** Préfixe des data-testid (plusieurs PEC dans une même page). */
  readonly prefixe = input('pec');
  protected readonly alerte = computed(() => alerteDe(this.compteurs()));
}
