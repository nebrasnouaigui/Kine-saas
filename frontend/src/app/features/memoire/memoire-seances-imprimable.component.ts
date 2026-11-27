import { DOCUMENT } from '@angular/common';
import { Component, ElementRef, effect, inject, input, signal, untracked, viewChild } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { ComptagePipe } from '../../core/i18n/comptage.pipe';
import { nomPatient } from '../../shared/nom-patient';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { MemoireSeances } from '../../core/api/memoire.models';
import { FormatJourPipe } from '../../core/i18n/format-date.pipe';
import { MemoireSeancesService } from './memoire-seances.service';

/**
 * Mémoire de séances d'une PEC (route /pec/:id/memoire, permission MEMOIRE_SEANCES_LIRE, S6b-6 et S6b-7) : liste datée des séances EFFECTUE rattachées
 * dans l'accord, nombre, première et dernière séance, fréquence prescrite, patient. Document d'accompagnement d'un dépôt : recalculé à chaque
 * ouverture, SANS numéro ni valeur de facture. Rendu HTML imprimé par le navigateur (ADR-023 : aucun PDF serveur), `dir` hérité de la langue.
 * Le serveur reste l'autorité (403 si la permission manque, 404 uniforme).
 */
@Component({
  selector: 'app-memoire-seances-imprimable',
  imports: [ComptagePipe, ErreurMetierComponent, FormatJourPipe, MatButtonModule, MatProgressBarModule, RouterLink, TranslatePipe],
  template: `
    <div class="actions no-print" data-testid="memoire-actions" role="group" [attr.aria-label]="'memoire.actions' | translate">
      <a mat-stroked-button [routerLink]="['/pec', id()]" data-testid="memoire-retour">{{ 'memoire.retour' | translate }}</a>
      @if (memoire()) {
        <button mat-flat-button type="button" (click)="imprimer()" data-testid="memoire-imprimer">{{ 'memoire.imprimer' | translate }}</button>
      }
    </div>

    @if (chargement()) {
      <mat-progress-bar class="no-print" mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="memoire-chargement" />
    }
    <div class="no-print" aria-live="polite" data-testid="memoire-annonce">
      @if (memoire(); as m) {
        <p class="resume">{{ ('memoire.pret' | comptage: m.nbSeances) | translate: { n: m.nbSeances } }}</p>
        @if (m.nbHorsAccordNonInclues > 0) {
          <p class="bandeau no-print" data-testid="memoire-hors-accord">{{ ('memoire.horsAccordNonIncluses' | comptage: m.nbHorsAccordNonInclues) | translate: { n: m.nbHorsAccordNonInclues } }}</p>
        }
      }
    </div>
    @if (erreur(); as e) {
      <app-erreur-metier [erreur]="e" testid="memoire-erreur" class="no-print" />
      <button mat-button type="button" (click)="charger()" data-testid="memoire-reessayer">{{ 'common.reessayer' | translate }}</button>
    }

    @if (memoire(); as m) {
      <article class="document-imprimable" data-testid="memoire-document">
        <header class="entete">
          <p class="cabinet" data-testid="memoire-cabinet">{{ m.cabinetNom }}</p>
          <h1 #titre tabindex="-1" data-testid="memoire-titre">{{ 'memoire.titre' | translate }}</h1>
          <p data-testid="memoire-date-edition">{{ 'memoire.dateEdition' | translate }} : <bdi dir="ltr">{{ m.dateEdition | formatJour }}</bdi></p>
        </header>

        <dl class="infos">
          <div><dt>{{ 'memoire.patient' | translate }}</dt><dd data-testid="memoire-patient">{{ nom(m.patient) }}</dd></div>
          <div><dt>{{ 'memoire.pec' | translate }}</dt><dd data-testid="memoire-pec-code"><bdi dir="ltr">{{ m.pecCode }}</bdi></dd></div>
          <div><dt>{{ 'memoire.praticien' | translate }}</dt><dd data-testid="memoire-praticien">{{ m.praticienNom }}</dd></div>
          <div>
            <dt>{{ 'memoire.frequence' | translate }}</dt>
            <dd data-testid="memoire-frequence">
              @if (m.frequenceParSemaine) {
                {{ ('memoire.frequenceValeur' | comptage: m.frequenceParSemaine) | translate: { n: m.frequenceParSemaine } }}
              } @else {
                {{ 'memoire.frequenceAbsente' | translate }}
              }
            </dd>
          </div>
          <div><dt>{{ 'memoire.nombre' | translate }}</dt><dd data-testid="memoire-nombre"><bdi dir="ltr">{{ m.nbSeances }}</bdi></dd></div>
          <div><dt>{{ 'memoire.premiere' | translate }}</dt><dd data-testid="memoire-premiere"><bdi dir="ltr">{{ m.premiereSeance | formatJour }}</bdi></dd></div>
          <div><dt>{{ 'memoire.derniere' | translate }}</dt><dd data-testid="memoire-derniere"><bdi dir="ltr">{{ m.derniereSeance | formatJour }}</bdi></dd></div>
        </dl>

        @if (m.seances.length) {
          <table class="lignes">
            <thead>
              <tr>
                <th scope="col" class="num">{{ 'memoire.numero' | translate }}</th>
                <th scope="col">{{ 'memoire.date' | translate }}</th>
              </tr>
            </thead>
            <tbody>
              @for (jour of m.seances; track $index) {
                <tr data-testid="memoire-seance">
                  <td class="num"><bdi dir="ltr">{{ $index + 1 }}</bdi></td>
                  <td><bdi dir="ltr">{{ jour | formatJour }}</bdi></td>
                </tr>
              }
            </tbody>
          </table>
        } @else {
          <p data-testid="memoire-vide">{{ 'memoire.vide' | translate }}</p>
        }

        <footer class="mentions">
          <p data-testid="memoire-notice">{{ 'memoire.notice' | translate }}</p>
        </footer>
      </article>
    }
  `,
  styles: `
    :host { display: block; padding: 1rem; }
    .actions { display: flex; flex-wrap: wrap; gap: 0.5rem; margin-block-end: 1rem; }
    .actions a, .actions button { min-block-size: 2.75rem; }
    .erreur { color: var(--mat-sys-error); }
    .resume { margin-block: 0.25rem; }
    .bandeau { padding: 0.5rem 0.75rem; border-inline-start: 4px solid var(--mat-sys-tertiary); background: var(--mat-sys-tertiary-container); color: var(--mat-sys-on-tertiary-container); }
    .document-imprimable { max-inline-size: 48rem; margin-inline: auto; padding: 1.5rem; border: 1px solid var(--mat-sys-outline-variant); border-radius: 0.5rem; background: var(--kine-imprime-fond); color: var(--kine-imprime-texte); }
    .entete { margin-block-end: 1rem; }
    .entete p { margin-block: 0.15rem; }
    .cabinet { font-weight: 700; }
    h1 { margin-block: 0.5rem; font-size: 1.6rem; outline: none; }
    .infos { display: grid; grid-template-columns: repeat(auto-fit, minmax(14rem, 1fr)); gap: 0.5rem 1.5rem; margin: 0 0 1rem; }
    .infos dt { font-weight: 600; font-size: 0.85rem; }
    .infos dd { margin: 0; overflow-wrap: anywhere; }
    .lignes { inline-size: 100%; border-collapse: collapse; margin-block: 1rem; font-variant-numeric: tabular-nums; }
    .lignes th, .lignes td { padding: 0.35rem 0.5rem; border-block-end: 1px solid var(--kine-neutre-bord); text-align: start; }
    .lignes .num { inline-size: 5rem; }
    .mentions { margin-block-start: 1.5rem; font-size: 0.85rem; font-style: italic; }
    @media print {
      :host { padding: 0; }
      .no-print { display: none !important; }
      .document-imprimable { border: 0; max-inline-size: none; padding: 0; }
      .lignes tr { break-inside: avoid; }
      * { print-color-adjust: exact; -webkit-print-color-adjust: exact; }
    }
  `,
})
export class MemoireSeancesImprimableComponent {
  /** Paramètre de route (`/pec/:id/memoire`) : identifiant de la PEC, lié par withComponentInputBinding. */
  readonly id = input.required<string>();

  protected readonly nom = nomPatient;
  private readonly service = inject(MemoireSeancesService);
  private readonly document = inject(DOCUMENT);
  private readonly titre = viewChild<ElementRef<HTMLElement>>('titre');

  protected readonly memoire = signal<MemoireSeances | null>(null);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<ErreurMetier | null>(null);

  constructor() {
    effect(() => {
      this.id();
      untracked(() => this.charger());
    });
    // Le titre prend le focus quand le document apparaît (lecteur d'écran, tablette : on sait que c'est prêt).
    effect(() => this.titre()?.nativeElement.focus());
  }

  protected charger(): void {
    this.chargement.set(true);
    this.erreur.set(null);
    this.service.lire(this.id()).subscribe({
      next: (m) => {
        this.chargement.set(false);
        this.memoire.set(m);
      },
      error: (e: unknown) => {
        this.chargement.set(false);
        this.memoire.set(null);
        this.erreur.set(erreurMetierDe(e));
      },
    });
  }

  protected imprimer(): void {
    this.document.defaultView?.print();
  }
}
