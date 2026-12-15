import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatPaginatorIntl, MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Router, RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { Declaration, DeclarationResume } from '../../core/api/declaration.models';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { ComptagePipe } from '../../core/i18n/comptage.pipe';
import { formaterDate } from '../../core/i18n/format-date.pipe';
import { PaginatorIntlI18n } from '../../core/i18n/paginator-intl';
import { ECRAN_MOBILE } from '../../core/layout/utilisation-mobile';
import { ReferentielStore } from '../../core/referentiel/referentiel.store';
import { statutDeclaration } from '../../core/statuts/statut-declaration';
import { BureauCnamPipe } from '../../shared/bureau-cnam/bureau-cnam.pipe';
import { DtPipe } from '../../shared/montant/dt.pipe';
import { ActionUi } from '../../shared/ui/action-ui';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { EtatVideListeComponent } from '../../shared/ui/etat-vide-liste.component';
import { optionsDialogue } from '../../shared/ui/options-dialogue';
import { ProchaineActionComponent } from '../../shared/ui/prochaine-action.component';
import { StatutBadgeComponent } from '../../shared/ui/statut-badge.component';
import { BureauDeclarationDialogComponent, BureauDeclarationDialogData } from './bureau-declaration-dialog.component';
import { DeclarationService } from './declaration.service';

/**
 * Liste des déclarations (route /declarations, permission DECLARATION_GERER) : la plus récente d'abord, paginée par le serveur. Chaque ligne : code DEC (ou « Brouillon du jj/mm/aaaa »
 * tant qu'il n'y en a pas), statut en mots, bureau, nombre de factures, total TTC. « Nouvelle déclaration » ouvre le choix du bureau puis la déclaration créée (un seul geste, L1.1).
 */
@Component({
  selector: 'app-declarations-liste',
  providers: [{ provide: MatPaginatorIntl, useClass: PaginatorIntlI18n }], // libellés traduits du paginateur : fournis ici, pas au démarrage (poids initial)
  imports: [BureauCnamPipe, ComptagePipe, DtPipe, ErreurMetierComponent, EtatVideListeComponent, MatButtonModule, MatPaginatorModule, MatProgressBarModule, ProchaineActionComponent, RouterLink, StatutBadgeComponent, TranslatePipe],
  template: `
    <header class="entete">
      <h1 data-testid="declarations-titre">{{ 'declaration.liste.titre' | translate }}</h1>
      <div class="actions">
        <app-prochaine-action [principale]="creer()" />
        <a mat-stroked-button routerLink="/declarations/a-declarer" data-testid="declarations-a-declarer">{{ 'declaration.liste.aDeclarer' | translate }}</a>
      </div>
    </header>
    <p class="intro">{{ 'declaration.liste.intro' | translate }}</p>
    @if (chargement()) {
      <mat-progress-bar mode="indeterminate" [attr.aria-label]="'declaration.chargement' | translate" data-testid="declarations-chargement" />
    }
    <div aria-live="polite">
      @if (erreur(); as e) {
        <app-erreur-metier [erreur]="e" testid="declarations-erreur" />
        <button mat-button type="button" (click)="charger()" data-testid="declarations-reessayer">{{ 'common.reessayer' | translate }}</button>
      }
    </div>

    @if (!chargement() && !erreur() && lignes().length === 0) {
      <app-etat-vide-liste code="DECLARATIONS" sansAction />
    }
    <ul class="liste">
      @for (d of lignes(); track d.id) {
        <li class="ligne" [attr.data-testid]="'declaration-ligne-' + d.id" [attr.data-code]="d.statut">
          <div class="qui">
            <strong class="titre">
              @if (d.codeAffiche) {
                <bdi dir="ltr">{{ d.codeAffiche }}</bdi>
              } @else {
                {{ 'declaration.brouillonDu' | translate: { date: jour(d.creeeLe) } }}
              }
            </strong>
            <app-statut-badge [libelleCle]="statut(d).libelleCle" [nuance]="statut(d).nuance" [code]="statut(d).code" />
            <span class="meta">{{ 'declaration.bureau' | translate }} : <bdi>{{ d.bureauCnam | bureauCnam: nomBureau(d.bureauCnam) }}</bdi></span>
          </div>
          <dl class="montants">
            <div><dt>{{ 'declaration.liste.total' | translate }}</dt><dd><bdi dir="ltr" class="montant">{{ d.totalTtcMillimes | dt }}</bdi></dd></div>
            <div><dd>{{ ('declaration.nbFactures' | comptage: d.nbFactures) | translate: { n: d.nbFactures } }}</dd></div>
          </dl>
          <a mat-flat-button [routerLink]="['/declarations', d.id]" [attr.aria-label]="'declaration.liste.ouvrirLabel' | translate: { nom: d.codeAffiche ?? ('declaration.brouillonDu' | translate: { date: jour(d.creeeLe) }) }"
            [attr.data-testid]="'declaration-ouvrir-' + d.id">{{ 'declaration.liste.ouvrir' | translate }}</a>
        </li>
      }
    </ul>
    @if (total() > taille) {
      <mat-paginator [length]="total()" [pageSize]="taille" [pageIndex]="page()" [pageSizeOptions]="[20, 50]" (page)="changerPage($event)" data-testid="declarations-paginator" />
    }
  `,
  styles: `
    :host { display: block; padding: var(--kine-espace-4); max-inline-size: 60rem; }
    .entete { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: var(--kine-espace-2) var(--kine-espace-3); }
    h1 { margin: 0; font-size: var(--kine-titre-page); }
    .actions { display: flex; flex-wrap: wrap; align-items: center; gap: var(--kine-espace-2); }
    .actions a { min-block-size: var(--kine-cible); }
    .intro { color: var(--kine-texte-secondaire); }
    .liste { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--kine-espace-2); }
    .ligne { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: var(--kine-espace-2) var(--kine-espace-4); padding: var(--kine-espace-3); border: 1px solid var(--kine-separateur); border-radius: var(--kine-rayon); background: var(--kine-surface); }
    .qui { display: flex; flex-wrap: wrap; align-items: center; gap: var(--kine-espace-1) var(--kine-espace-3); flex: 1; min-inline-size: 0; }
    .meta { color: var(--kine-texte-secondaire); }
    .montants { display: flex; flex-wrap: wrap; gap: var(--kine-espace-1) var(--kine-espace-4); margin: 0; align-items: baseline; }
    .montants dt { font-size: var(--kine-texte-petit); color: var(--kine-texte-secondaire); }
    .montants dd { margin: 0; font-weight: 600; }
    .montant { font-variant-numeric: tabular-nums; unicode-bidi: isolate; }
    .ligne a { min-block-size: var(--kine-cible); }
  `,
})
export class DeclarationsListeComponent {
  private readonly service = inject(DeclarationService);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  private readonly cabinet = inject(CabinetStore);
  private readonly referentiel = inject(ReferentielStore);
  private readonly mobile = inject(ECRAN_MOBILE);

  protected taille = 20;
  protected readonly page = signal(0);
  protected readonly total = signal(0);
  protected readonly lignes = signal<DeclarationResume[]>([]);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<ErreurMetier | null>(null);
  private sequence = 0;

  /** UN bouton principal : « Nouvelle déclaration » (sans le droit : « À faire par le kiné »). */
  protected readonly creer = computed<ActionUi>(() => ({
    id: 'nouvelle', libelleCle: 'declaration.liste.nouvelle', roleLibelleCle: 'declaration.liste.roleNouvelle', testid: 'declarations-nouvelle', permission: 'DECLARATION_GERER',
    declencher: () => this.nouvelle(),
  }));

  constructor() {
    this.referentiel.charger();
    this.charger();
  }

  protected statut(d: DeclarationResume) {
    return statutDeclaration(d.statut);
  }

  protected nomBureau(code: string): string | null {
    return this.referentiel.nomDuBureau(code);
  }

  protected jour(instant: string): string {
    return formaterDate(instant, false, this.cabinet.fuseau()).slice(0, 10);
  }

  protected changerPage(e: PageEvent | { pageIndex: number; pageSize: number }): void {
    this.taille = e.pageSize;
    this.page.set(e.pageIndex);
    this.charger();
  }

  protected charger(): void {
    const numero = ++this.sequence;
    this.chargement.set(true);
    this.erreur.set(null);
    this.service.lister(this.page(), this.taille).subscribe({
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

  /** Choix du bureau, puis la déclaration créée s'ouvre aussitôt (peu de clics). */
  protected nouvelle(): void {
    const data: BureauDeclarationDialogData = { mode: 'creer' };
    this.dialog
      .open<BureauDeclarationDialogComponent, BureauDeclarationDialogData, Declaration>(BureauDeclarationDialogComponent, { ...optionsDialogue(this.mobile()), data })
      .afterClosed()
      .subscribe((d) => {
        if (d) void this.router.navigate(['/declarations', d.id]);
      });
  }
}
