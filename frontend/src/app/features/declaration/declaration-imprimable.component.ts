import { DOCUMENT } from '@angular/common';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { Declaration } from '../../core/api/declaration.models';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { ComptagePipe } from '../../core/i18n/comptage.pipe';
import { aujourdhuiCabinet } from '../../core/i18n/dates-cabinet';
import { FormatJourPipe } from '../../core/i18n/format-date.pipe';
import { statutDeclaration } from '../../core/statuts/statut-declaration';
import { DtPipe } from '../../shared/montant/dt.pipe';
import { NumeroDocumentComponent } from '../../shared/numero-document/numero-document.component';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { DeclarationService } from './declaration.service';

/**
 * Déclaration RÉCAPITULATIVE à imprimer (route /declarations/:id/imprimer, permission DECLARATION_GERER) : le code DEC, le bureau, une ligne par facture et les totaux. HTML imprimé
 * par le navigateur (ADR-023, aucun PDF serveur), UN document sur UNE page. Les totaux sont ceux du serveur, identiques à l'écran du détail (jamais recalculés ici). Aucune donnée
 * d'affiliation, de téléphone ni de naissance (le contrat n'en porte pas), aucune mention « compatible CNAM ». « Déposée » ne dit jamais « acceptée ».
 */
@Component({
  selector: 'app-declaration-imprimable',
  imports: [ComptagePipe, DtPipe, ErreurMetierComponent, FormatJourPipe, MatButtonModule, MatProgressBarModule, NumeroDocumentComponent, RouterLink, TranslatePipe],
  template: `
    <div class="actions no-print" data-testid="decl-doc-actions" role="group" [attr.aria-label]="'declaration.doc.actions' | translate">
      <a mat-stroked-button [routerLink]="['/declarations', id()]" data-testid="decl-doc-retour">{{ 'declaration.doc.retour' | translate }}</a>
      @if (declaration()) {
        <button mat-flat-button type="button" (click)="imprimer()" data-testid="decl-doc-imprimer">{{ 'declaration.doc.imprimer' | translate }}</button>
      }
    </div>

    @if (chargement()) {
      <mat-progress-bar class="no-print" mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="decl-doc-chargement" />
    }
    @if (erreur(); as e) {
      <app-erreur-metier [erreur]="e" testid="decl-doc-erreur" class="no-print" />
      <button mat-button type="button" class="no-print" (click)="charger()" data-testid="decl-doc-reessayer">{{ 'common.reessayer' | translate }}</button>
    }

    @if (declaration(); as d) {
      <article class="document-imprimable" data-testid="decl-doc">
        <header class="entete">
          <h1 data-testid="decl-doc-titre">{{ 'declaration.doc.titre' | translate }}</h1>
          @if (d.codeAffiche) {
            <p class="code">{{ 'declaration.doc.code' | translate }} : <bdi dir="ltr" data-testid="decl-doc-code">{{ d.codeAffiche }}</bdi></p>
          }
          <p data-testid="decl-doc-statut">{{ statut().libelleCle | translate }}</p>
          <p>{{ 'declaration.bureau' | translate }} : <bdi dir="ltr" data-testid="decl-doc-bureau">{{ d.bureauCnam }}</bdi></p>
          @if (d.dateDepot) {
            <p data-testid="decl-doc-depot">{{ 'declaration.doc.deposeeLe' | translate }} <bdi dir="ltr">{{ d.dateDepot | formatJour }}</bdi></p>
          }
          <p data-testid="decl-doc-edition">{{ 'declaration.doc.editeeLe' | translate }} <bdi dir="ltr">{{ aujourdhui | formatJour }}</bdi></p>
        </header>

        <table class="lignes">
          <caption class="lecteur">{{ 'declaration.detail.tableau' | translate }}</caption>
          <thead>
            <tr>
              <th scope="col">{{ 'declaration.detail.col.patient' | translate }}</th>
              <th scope="col">{{ 'declaration.detail.col.pec' | translate }}</th>
              <th scope="col">{{ 'declaration.detail.col.numero' | translate }}</th>
              <th scope="col">{{ 'declaration.detail.col.date' | translate }}</th>
              <th scope="col">{{ 'declaration.doc.col.periode' | translate }}</th>
              <th scope="col">{{ 'declaration.detail.col.seances' | translate }}</th>
              <th scope="col" class="droite">{{ 'declaration.detail.col.total' | translate }}</th>
            </tr>
          </thead>
          <tbody>
            @for (l of d.lignes; track l.factureId) {
              <tr [attr.data-testid]="'decl-doc-ligne-' + l.factureId">
                <th scope="row" class="patient">{{ l.clientNom }}</th>
                <td><bdi dir="ltr">{{ l.pecCode }}</bdi></td>
                <td><app-numero-document [numero]="l.numeroAffiche" /></td>
                <td><bdi dir="ltr">{{ l.dateEmission | formatJour }}</bdi></td>
                <td><bdi dir="ltr">{{ l.datePremiereSeance | formatJour }} - {{ l.dateDerniereSeance | formatJour }}</bdi></td>
                <td><bdi dir="ltr">{{ l.nbSeances }}</bdi></td>
                <td class="droite"><bdi dir="ltr" class="montant">{{ l.totalTtcMillimes | dt }}</bdi></td>
              </tr>
            }
          </tbody>
        </table>

        <dl class="totaux">
          <div><dt>{{ 'declaration.detail.factures' | translate }}</dt><dd data-testid="decl-doc-nb"><bdi dir="ltr">{{ ('declaration.nbFactures' | comptage: d.resume.nbFactures) | translate: { n: d.resume.nbFactures } }}</bdi></dd></div>
          <div><dt>{{ 'declaration.detail.ht' | translate }}</dt><dd data-testid="decl-doc-ht"><bdi dir="ltr" class="montant">{{ d.resume.totalHtMillimes | dt }}</bdi></dd></div>
          <div><dt>{{ 'declaration.detail.tva' | translate }}</dt><dd data-testid="decl-doc-tva"><bdi dir="ltr" class="montant">{{ d.resume.totalTvaMillimes | dt }}</bdi></dd></div>
          <div class="ttc"><dt>{{ 'declaration.detail.ttc' | translate }}</dt><dd data-testid="decl-doc-ttc"><bdi dir="ltr" class="montant">{{ d.resume.totalTtcMillimes | dt }}</bdi></dd></div>
        </dl>

        <footer class="mentions">
          <p data-testid="decl-doc-notice">{{ 'declaration.doc.notice' | translate }}</p>
        </footer>
      </article>
    }
  `,
  styles: `
    :host { display: block; padding: var(--kine-espace-4); }
    .actions { display: flex; flex-wrap: wrap; gap: var(--kine-espace-2); margin-block-end: var(--kine-espace-3); }
    .actions a, .actions button { min-block-size: var(--kine-cible); }
    .lecteur { position: absolute; inline-size: 1px; block-size: 1px; overflow: hidden; clip-path: inset(50%); white-space: nowrap; }
    .document-imprimable { max-inline-size: 56rem; margin-inline: auto; padding: 1.5rem; border: 1px solid var(--mat-sys-outline-variant); border-radius: 0.5rem; background: var(--kine-imprime-fond); color: var(--kine-imprime-texte); }
    .entete p { margin-block: 0.15rem; }
    .entete h1 { margin: 0 0 0.5rem; font-size: 1.6rem; }
    .code { font-weight: 700; font-size: 1.15rem; }
    .lignes { inline-size: 100%; border-collapse: collapse; margin-block: 1rem; font-variant-numeric: tabular-nums; }
    .lignes th, .lignes td { padding: 0.3rem 0.5rem; border-block-end: 1px solid var(--kine-neutre-bord); text-align: start; vertical-align: top; }
    .lignes .droite { text-align: end; }
    .lignes .patient { font-weight: 600; }
    .montant { font-variant-numeric: tabular-nums; unicode-bidi: isolate; direction: ltr; }
    .totaux { max-inline-size: 22rem; margin-inline-start: auto; }
    .totaux div { display: flex; justify-content: space-between; gap: 1rem; padding-block: 0.15rem; }
    .totaux dd, .totaux dt { margin: 0; }
    .totaux .ttc { font-weight: 700; border-block-start: 2px solid var(--kine-imprime-texte); margin-block-start: 0.25rem; padding-block-start: 0.4rem; }
    .mentions { margin-block-start: 1.5rem; font-size: 0.85rem; font-style: italic; }
    @media print {
      :host { padding: 0; }
      .no-print { display: none !important; }
      .document-imprimable { border: 0; max-inline-size: none; padding: 0; }
      tr { break-inside: avoid; }
      * { print-color-adjust: exact; -webkit-print-color-adjust: exact; }
    }
  `,
})
export class DeclarationImprimableComponent {
  /** Paramètre de route (`/declarations/:id/imprimer`), lié par withComponentInputBinding. */
  readonly id = input.required<string>();

  private readonly service = inject(DeclarationService);
  private readonly document = inject(DOCUMENT);
  private readonly cabinet = inject(CabinetStore);

  protected readonly declaration = signal<Declaration | null>(null);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<ErreurMetier | null>(null);
  protected readonly statut = computed(() => statutDeclaration(this.declaration()?.statut ?? ''));
  /** Jour du cabinet (yyyy-MM-dd) de l'édition du document. */
  protected readonly aujourdhui = aujourdhuiCabinet(this.cabinet.fuseau());

  constructor() {
    effect(() => {
      this.id();
      untracked(() => this.charger());
    });
  }

  protected charger(): void {
    this.chargement.set(true);
    this.erreur.set(null);
    this.service.lire(this.id()).subscribe({
      next: (d) => {
        this.chargement.set(false);
        this.declaration.set(d);
      },
      error: (e: unknown) => {
        this.chargement.set(false);
        this.declaration.set(null);
        this.erreur.set(erreurMetierDe(e));
      },
    });
  }

  protected imprimer(): void {
    this.document.defaultView?.print();
  }
}
