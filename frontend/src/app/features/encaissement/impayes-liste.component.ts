import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatPaginatorIntl, MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { Encaissement } from '../../core/api/encaissement.models';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { FormatDatePipe } from '../../core/i18n/format-date.pipe';
import { PaginatorIntlI18n } from '../../core/i18n/paginator-intl';
import { DtPipe } from '../../shared/montant/dt.pipe';
import { EtatVideListeComponent } from '../../shared/ui/etat-vide-liste.component';
import { EncaissementService } from './encaissement.service';

/**
 * Impayés des patients (route /impayes, permission ENCAISSER) : encaissements OUVERTS dont le solde est supérieur à 0, paginés par le serveur
 * (aucun calcul côté écran). Chaque ligne mène au détail pour encaisser le solde. Le signal « part CNAM à régulariser » est celui du serveur.
 * Filtre optionnel sur un patient (paramètre d'adresse `patientId`, depuis la fiche).
 */
@Component({
  selector: 'app-impayes-liste',
  providers: [{ provide: MatPaginatorIntl, useClass: PaginatorIntlI18n }], // libellés traduits du paginateur : fournis ici, pas au démarrage (poids initial)
  imports: [ErreurMetierComponent, EtatVideListeComponent, DtPipe, FormatDatePipe, MatButtonModule, MatPaginatorModule, MatProgressBarModule, RouterLink, TranslatePipe],
  template: `
    <h1 data-testid="impayes-titre">{{ 'impayes.titre' | translate }}</h1>
    @if (patientId()) {
      <p class="filtre" data-testid="impayes-filtre">
        {{ 'impayes.filtre' | translate }}
        <a mat-button routerLink="/impayes" data-testid="impayes-tous">{{ 'impayes.tous' | translate }}</a>
      </p>
    }
    @if (chargement()) {
      <mat-progress-bar mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="impayes-chargement" />
    }
    <div aria-live="polite">
      @if (erreur(); as e) {
      <app-erreur-metier [erreur]="e" testid="impayes-erreur" />
      <button mat-button type="button" (click)="charger()" data-testid="impayes-reessayer">{{ 'common.reessayer' | translate }}</button>
    }
    </div>

    @if (!chargement() && !erreur() && lignes().length === 0) {
      <app-etat-vide-liste code="IMPAYES" />
    }
    <ul class="liste">
      @for (e of lignes(); track e.id) {
        <li class="ligne" [attr.data-testid]="'impayes-ligne-' + e.id">
          <div class="qui">
            <strong>{{ e.patient.prenom }} {{ e.patient.nom }}</strong>
            <span>{{ e.debutSeance | formatDate }}</span>
            @if (e.regularisation.requise) {
              <span class="etiquette" [attr.data-testid]="'impayes-regularisation-' + e.id">{{ 'impayes.aRegulariser' | translate }}</span>
            }
          </div>
          <dl class="montants">
            <div>
              <dt>{{ 'impayes.col.reste' | translate }}</dt>
              <dd class="montant" [attr.data-testid]="'impayes-reste-' + e.id">{{ e.resteAChargeMillimes | dt }}</dd>
            </div>
            <div class="solde">
              <dt>{{ 'impayes.col.solde' | translate }}</dt>
              <dd class="montant" [attr.data-testid]="'impayes-solde-' + e.id">{{ e.soldeMillimes | dt }}</dd>
            </div>
          </dl>
          <a mat-flat-button [routerLink]="['/encaissements', e.id]" [attr.aria-label]="'impayes.ouvrirLabel' | translate: { patient: e.patient.prenom + ' ' + e.patient.nom }"
            [attr.data-testid]="'impayes-ouvrir-' + e.id">{{ 'impayes.ouvrir' | translate }}</a>
        </li>
      }
    </ul>
    <mat-paginator [length]="total()" [pageSize]="taille" [pageIndex]="page()" [pageSizeOptions]="[20, 50]" (page)="changerPage($event)" data-testid="impayes-paginator" />
  `,
  styles: `
    :host { display: block; padding: 1rem; max-inline-size: 60rem; }
    .liste { list-style: none; margin: 0; padding: 0; display: grid; gap: 0.5rem; }
    .ligne { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.5rem 1.5rem; padding: 0.75rem 1rem; border: 1px solid var(--mat-sys-outline-variant); border-radius: 0.5rem; }
    .qui { display: flex; flex-wrap: wrap; align-items: baseline; gap: 0.5rem 0.75rem; flex: 1; }
    .montants { display: flex; gap: 1.5rem; margin: 0; }
    .montants div { display: grid; }
    .montants dt { opacity: 0.85; font-size: 0.85rem; }
    .montants dd { margin: 0; }
    .solde { font-weight: 700; }
    .montant { font-variant-numeric: tabular-nums; unicode-bidi: isolate; direction: ltr; }
    .etiquette { padding: 0.1rem 0.6rem; border-radius: 1rem; background: var(--mat-sys-tertiary-container); color: var(--mat-sys-on-tertiary-container); }
    .ligne a { min-block-size: 2.75rem; }
    .erreur { color: var(--mat-sys-error); }
  `,
})
export class ImpayesListeComponent {
  /** Paramètre d'adresse `?patientId=` (withComponentInputBinding) : impayés d'un seul patient. */
  readonly patientId = input<string | undefined>(undefined);

  private readonly service = inject(EncaissementService);
  protected taille = 20;
  protected readonly page = signal(0);
  protected readonly total = signal(0);
  protected readonly lignes = signal<Encaissement[]>([]);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<ErreurMetier | null>(null);
  private sequence = 0;

  constructor() {
    effect(() => {
      this.patientId();
      untracked(() => {
        this.page.set(0);
        this.charger();
      });
    });
  }

  protected changerPage(e: PageEvent): void {
    this.taille = e.pageSize;
    this.page.set(e.pageIndex);
    this.charger();
  }

  protected charger(): void {
    const numero = ++this.sequence;
    this.chargement.set(true);
    this.erreur.set(null);
    this.service.impayes(this.page(), this.taille, this.patientId() ?? null).subscribe({
      next: (p) => {
        if (numero !== this.sequence) return;
        this.chargement.set(false);
        this.lignes.set(p.content);
        this.total.set(p.totalElements);
      },
      error: (e: unknown) => {
        if (numero !== this.sequence) return;
        this.chargement.set(false);
        this.lignes.set([]);
        this.erreur.set(erreurMetierDe(e));
      },
    });
  }
}
