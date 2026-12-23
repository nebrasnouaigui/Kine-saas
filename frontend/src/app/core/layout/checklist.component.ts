import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { PremiersPasService } from '../api/premiers-pas.service';
import { IconeComponent } from '../../shared/ui/icone.component';

/**
 * Checklist « premiers pas » de l'accueil (S-UI-4a, U4a.2 à U4a.4). Le SERVEUR fait autorité : « n sur total », étapes, liens et masquage viennent de
 * `GET /moi/premiers-pas` (avancement dérivé des données du cabinet, jamais stocké). Le front ne recalcule rien et ne déduit pas les droits :
 * étape non faite + `lienFront` nul = « Demandez au kiné… » sans lien. Une seule lecture par affichage : à « faites = total » la première lecture
 * montre le message de fin et le serveur la mémorise (une seconde lecture renverrait « masquée »).
 */
@Component({
  selector: 'app-checklist',
  imports: [RouterLink, TranslatePipe, MatButtonModule, IconeComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (vue(); as v) {
      <section class="checklist" data-testid="checklist" aria-labelledby="checklist-titre">
        <div class="tete">
          <h2 id="checklist-titre">{{ 'premiersPas.titre' | translate }}</h2>
          <span class="progression" data-testid="checklist-progression">{{ 'premiersPas.progression' | translate: { faites: v.faites, total: v.total } }}</span>
        </div>
        <progress class="barre" data-testid="checklist-barre" [value]="v.faites" [max]="v.total"
          [attr.aria-label]="'premiersPas.progressionLabel' | translate: { faites: v.faites, total: v.total }"></progress>
        @if (fin()) {
          <div class="fin" data-testid="checklist-fin" role="status">
            <app-icone nom="coche" grand />
            <div>
              <strong>{{ 'premiersPas.fin.titre' | translate }}</strong>
              <p>{{ 'premiersPas.fin.texte' | translate }}</p>
            </div>
          </div>
        } @else {
          <ol class="etapes">
            @for (e of v.etapes; track e.code) {
              <li class="etape" [attr.data-testid]="'checklist-etape-' + e.code" [attr.data-code]="e.code" [attr.data-fait]="e.fait">
                @if (e.fait) {
                  <span class="icone fait"><app-icone nom="coche" /></span>
                  <span class="libelle">{{ 'premiersPas.etape.' + e.code + '.libelle' | translate }}</span>
                  <span class="etat">{{ 'premiersPas.fait' | translate }}</span>
                } @else if (e.lienFront) {
                  <a class="lien" [routerLink]="e.lienFront" [attr.data-testid]="'checklist-lien-' + e.code">
                    <span class="icone"><app-icone nom="cercle" /></span>
                    <span class="libelle">{{ 'premiersPas.etape.' + e.code + '.libelle' | translate }}</span>
                    <app-icone nom="chevron" reflechir />
                  </a>
                } @else {
                  <span class="icone"><app-icone nom="cercle" /></span>
                  <span class="libelle">{{ 'premiersPas.etape.' + e.code + '.libelle' | translate }}</span>
                  <span class="demande" [attr.data-testid]="'checklist-demande-' + e.code">{{ 'premiersPas.etape.' + e.code + '.demande' | translate }}</span>
                }
              </li>
            }
          </ol>
        }
        @if (erreurMasquage()) {
          <p class="erreur" role="alert" data-testid="checklist-erreur">{{ 'premiersPas.erreurMasquage' | translate }}</p>
        }
        <button mat-button type="button" class="masquer" data-testid="checklist-masquer" [disabled]="enCours()"
          [attr.aria-label]="fin() ? null : ('premiersPas.masquerLabel' | translate)" (click)="masquer()">
          {{ (fin() ? 'premiersPas.fin.fermer' : 'premiersPas.masquer') | translate }}
        </button>
      </section>
    }
  `,
  styles: `
    :host { display: block; }
    .checklist { display: flex; flex-direction: column; gap: var(--kine-espace-2); padding: var(--kine-espace-3); background: var(--kine-surface); border: 1px solid var(--kine-separateur); border-radius: var(--kine-rayon); }
    .tete { display: flex; align-items: baseline; justify-content: space-between; gap: var(--kine-espace-2); }
    h2 { margin: 0; font-size: var(--kine-titre-section); }
    .progression { font-weight: 700; }
    .barre { inline-size: 100%; block-size: 0.5rem; accent-color: var(--kine-primaire); }
    .etapes { list-style: none; margin: 0; padding: 0; }
    .etape { display: flex; flex-wrap: wrap; align-items: center; gap: var(--kine-espace-2); min-block-size: var(--kine-cible); border-block-end: 1px solid var(--kine-separateur); }
    .etape:last-child { border-block-end: 0; }
    .lien { display: flex; flex: 1; align-items: center; gap: var(--kine-espace-2); min-block-size: var(--kine-cible); color: var(--kine-texte); text-decoration: none; font-weight: 600; }
    .libelle { flex: 1; min-inline-size: 0; }
    .icone { display: inline-flex; color: var(--kine-texte-secondaire); }
    .icone.fait { color: var(--kine-succes-texte); }
    .etat { font-size: var(--kine-texte-petit); color: var(--kine-succes-texte); font-weight: 600; }
    .demande { flex-basis: 100%; padding-inline-start: 1.75rem; padding-block-end: var(--kine-espace-2); font-size: var(--kine-texte-petit); color: var(--kine-neutre-texte); }
    .fin { display: flex; align-items: flex-start; gap: var(--kine-espace-3); padding: var(--kine-espace-3); background: var(--kine-succes-fond); color: var(--kine-succes-texte); border: 1px solid var(--kine-succes-bord); border-radius: var(--kine-rayon); }
    .fin p { margin: 0; }
    .erreur { margin: 0; color: var(--kine-erreur-texte); font-weight: 600; }
    .masquer { align-self: flex-end; min-block-size: var(--kine-cible); }
  `,
})
export class ChecklistComponent {
  private readonly service = inject(PremiersPasService);
  protected readonly enCours = signal(false);
  protected readonly erreurMasquage = signal(false);

  /** Rien tant que la lecture n'a pas abouti, en cas d'échec, ou si le serveur dit « masquée ». */
  protected readonly vue = computed(() => {
    const etat = this.service.etat();
    return etat && !etat.masquee ? etat : null;
  });
  protected readonly fin = computed(() => {
    const v = this.vue();
    return !!v && v.total > 0 && v.faites === v.total;
  });

  constructor() {
    this.service.charger();
  }

  protected masquer(): void {
    this.enCours.set(true);
    this.erreurMasquage.set(false);
    this.service.masquage(true).subscribe({
      next: () => this.enCours.set(false),
      error: () => {
        this.enCours.set(false);
        this.erreurMasquage.set(true);
      },
    });
  }
}
