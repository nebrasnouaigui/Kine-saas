import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Router, RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { ADeclarer, ADeclarerItem } from '../../core/api/declaration.models';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { ComptagePipe } from '../../core/i18n/comptage.pipe';
import { FormatJourPipe } from '../../core/i18n/format-date.pipe';
import { ReferentielStore } from '../../core/referentiel/referentiel.store';
import { BureauCnamPipe } from '../../shared/bureau-cnam/bureau-cnam.pipe';
import { DtPipe } from '../../shared/montant/dt.pipe';
import { NumeroDocumentComponent } from '../../shared/numero-document/numero-document.component';
import { ActionUi } from '../../shared/ui/action-ui';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { EtatVideListeComponent } from '../../shared/ui/etat-vide-liste.component';
import { ProchaineActionComponent } from '../../shared/ui/prochaine-action.component';
import { StatutBadgeComponent } from '../../shared/ui/statut-badge.component';
import { DeclarationService } from './declaration.service';

interface GroupeBureau {
  bureau: string;
  items: ADeclarerItem[];
}

/**
 * « À déclarer » (route /declarations/a-declarer, permission DECLARATION_GERER) : les factures CNAM émises qui ne sont dans aucune déclaration, regroupées par BUREAU (une
 * déclaration = un bureau). Une facture en alerte (dernière séance il y a plus de N jours, seuil du cabinet) porte un badge « En alerte » ; aucune échéance légale n'est affichée.
 * Mode essai : le message dit que les factures d'essai ne se déclarent pas (rien n'est proposé). « Préparer une déclaration » crée le brouillon DU BUREAU du groupe et l'ouvre
 * (un clic). Le serveur décide de ce qui est déclarable : l'écran ne filtre ni ne recalcule rien.
 */
@Component({
  selector: 'app-a-declarer-page',
  imports: [BureauCnamPipe, ComptagePipe, DtPipe, ErreurMetierComponent, EtatVideListeComponent, FormatJourPipe, MatButtonModule, MatProgressBarModule, NumeroDocumentComponent, ProchaineActionComponent, RouterLink, StatutBadgeComponent, TranslatePipe],
  template: `
    <header class="entete">
      <h1 data-testid="a-declarer-titre">{{ 'declaration.aDeclarer.titre' | translate }}</h1>
      @if (items().length > 0) {
        <a mat-stroked-button routerLink="/declarations" data-testid="a-declarer-liste">{{ 'declaration.liste.titre' | translate }}</a>
      }
    </header>
    <p class="intro">{{ 'declaration.aDeclarer.intro' | translate }}</p>
    @if (chargement()) {
      <mat-progress-bar mode="indeterminate" [attr.aria-label]="'declaration.chargement' | translate" data-testid="a-declarer-chargement" />
    }
    <div aria-live="polite">
      @if (erreur(); as e) {
        <app-erreur-metier [erreur]="e" testid="a-declarer-erreur" />
        @if (erreurChargement()) {
          <button mat-button type="button" (click)="charger()" data-testid="a-declarer-reessayer">{{ 'common.reessayer' | translate }}</button>
        }
      }
    </div>

    @if (liste(); as l) {
      @if (l.modeEssai) {
        <p class="bandeau info" role="status" data-testid="a-declarer-mode-essai">{{ 'declaration.aDeclarer.modeEssai' | translate }}</p>
      }
      @if (l.nbEssaiIgnorees > 0) {
        <p class="note" data-testid="a-declarer-essai-ignorees">{{ ('declaration.aDeclarer.essaiIgnorees' | comptage: l.nbEssaiIgnorees) | translate: { n: l.nbEssaiIgnorees } }}</p>
      }
      @if (l.items.length === 0) {
        <app-etat-vide-liste code="A_DECLARER" />
      } @else {
        <p class="resume" data-testid="a-declarer-resume">{{ 'declaration.aDeclarer.resume' | translate: { n: l.items.length, alertes: nbAlertes(), seuil: l.seuilJours } }}</p>
        @if (l.tronque) {
          <p class="bandeau attention" data-nuance="attention" role="status" data-testid="a-declarer-tronque">{{ 'declaration.aDeclarer.tronque' | translate }}</p>
        }
      }
      @for (g of groupes(); track g.bureau) {
        <section class="groupe" [attr.data-testid]="'a-declarer-bureau-' + g.bureau" [attr.aria-label]="'declaration.aDeclarer.groupe' | translate: { bureau: g.bureau }">
          <header class="tete-groupe">
            <h2><bdi>{{ g.bureau | bureauCnam: nomBureau(g.bureau) }}</bdi></h2>
            <app-prochaine-action [principale]="preparer(g.bureau)" />
          </header>
          <ul class="liste">
            @for (i of g.items; track i.factureId) {
              <li class="ligne" [attr.data-testid]="'a-declarer-ligne-' + i.factureId" [attr.data-alerte]="i.enAlerte ? 'true' : 'false'">
                <div class="corps">
                  <strong>{{ i.clientNom }}</strong>
                  <span class="meta">
                    <bdi dir="ltr">{{ i.pecCode }}</bdi>
                    <app-numero-document [numero]="i.numeroAffiche" />
                    <span>{{ i.dateEmission | formatJour }}</span>
                    <span>{{ ('declaration.aDeclarer.seances' | comptage: i.nbSeances) | translate: { n: i.nbSeances } }}</span>
                  </span>
                  <span class="anciennete">{{ anciennete(i) | translate: { n: i.ancienneteJours } }}</span>
                </div>
                <div class="droite">
                  <bdi dir="ltr" class="montant">{{ i.totalTtcMillimes | dt }}</bdi>
                  @if (i.enAlerte) {
                    <app-statut-badge libelleCle="declaration.aDeclarer.alerte" nuance="attention" code="EN_ALERTE" />
                  }
                </div>
              </li>
            }
          </ul>
        </section>
      }
    }
  `,
  styles: `
    :host { display: block; padding: var(--kine-espace-4); max-inline-size: 60rem; }
    .entete { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: var(--kine-espace-2) var(--kine-espace-3); }
    h1 { margin: 0; font-size: var(--kine-titre-page); }
    h2 { margin: 0; font-size: var(--kine-titre-section); }
    .intro { color: var(--kine-texte-secondaire); }
    .entete a { min-block-size: var(--kine-cible); }
    .resume { font-weight: 600; }
    .note { color: var(--kine-texte-secondaire); font-size: var(--kine-texte-petit); }
    .bandeau { padding: var(--kine-espace-3); border-radius: var(--kine-rayon); border-inline-start: 4px solid; }
    .info { background: var(--kine-cours-fond); color: var(--kine-cours-texte); }
    .attention { background: var(--kine-attention-fond); color: var(--kine-attention-texte); }
    .groupe { margin-block-end: var(--kine-espace-4); }
    .tete-groupe { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: var(--kine-espace-2) var(--kine-espace-3); margin-block-end: var(--kine-espace-2); }
    .tete-groupe app-prochaine-action { inline-size: min(100%, 22rem); }
    .liste { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--kine-espace-2); }
    .ligne { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: var(--kine-espace-2) var(--kine-espace-3); padding: var(--kine-espace-3); border: 1px solid var(--kine-separateur); border-inline-start: 4px solid var(--kine-neutre-bord); border-radius: var(--kine-rayon); background: var(--kine-surface); }
    .ligne[data-alerte='true'] { border-inline-start-color: var(--kine-attention-bord); }
    .corps { display: grid; gap: var(--kine-espace-1); flex: 1; min-inline-size: 12rem; }
    .meta { display: flex; flex-wrap: wrap; gap: var(--kine-espace-1) var(--kine-espace-3); color: var(--kine-texte-secondaire); font-size: var(--kine-texte-petit); }
    .anciennete { font-size: var(--kine-texte-petit); }
    .droite { display: flex; flex-wrap: wrap; align-items: center; gap: var(--kine-espace-2); }
    .montant { font-variant-numeric: tabular-nums; unicode-bidi: isolate; font-weight: 700; }
  `,
})
export class ADeclarerPageComponent {
  private readonly service = inject(DeclarationService);
  private readonly referentiel = inject(ReferentielStore);
  private readonly router = inject(Router);

  protected readonly liste = signal<ADeclarer | null>(null);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<ErreurMetier | null>(null);
  protected readonly erreurChargement = signal(false);
  private readonly occupe = signal(false);
  private sequence = 0;

  protected readonly items = computed(() => this.liste()?.items ?? []);
  protected readonly nbAlertes = computed(() => this.items().filter((i) => i.enAlerte).length);
  /** Un groupe par bureau, dans l'ordre du serveur (déjà trié par bureau puis numéro). */
  protected readonly groupes = computed<GroupeBureau[]>(() => {
    const groupes: GroupeBureau[] = [];
    for (const i of this.items()) {
      const g = groupes.find((x) => x.bureau === i.bureauCnam);
      if (g) g.items.push(i);
      else groupes.push({ bureau: i.bureauCnam, items: [i] });
    }
    return groupes;
  });

  constructor() {
    this.referentiel.charger();
    this.charger();
  }

  protected nomBureau(code: string): string | null {
    return this.referentiel.nomDuBureau(code);
  }

  protected anciennete(i: ADeclarerItem): string {
    if (i.ancienneteJours <= 0) return 'declaration.aDeclarer.anciennete.aujourdhui';
    return i.ancienneteJours === 1 ? 'declaration.aDeclarer.anciennete.une' : 'declaration.aDeclarer.anciennete.plusieurs';
  }

  /** Le bouton principal d'un groupe (sans le droit : « À faire par le kiné », garde unique dans `ProchaineAction`). */
  protected preparer(bureau: string): ActionUi {
    return {
      id: `creer-${bureau}`, libelleCle: 'declaration.aDeclarer.preparer', ariaLabelCle: 'declaration.aDeclarer.preparerLabel', ariaLabelParametres: { bureau },
      roleLibelleCle: 'declaration.aDeclarer.rolePreparer', testid: `a-declarer-creer-${bureau}`, permission: 'DECLARATION_GERER',
      desactivee: this.occupe(), raisonCle: 'common.chargement', declencher: () => this.creer(bureau),
    };
  }

  protected charger(): void {
    const numero = ++this.sequence;
    this.chargement.set(true);
    this.erreur.set(null);
    this.erreurChargement.set(false);
    this.service.aDeclarer().subscribe({
      next: (l) => {
        if (numero !== this.sequence) return;
        this.chargement.set(false);
        this.liste.set(l);
      },
      error: (e: unknown) => {
        if (numero !== this.sequence) return;
        this.chargement.set(false);
        this.liste.set(null);
        this.erreurChargement.set(true);
        this.erreur.set(erreurMetierDe(e));
      },
    });
  }

  /** Crée le brouillon du bureau du groupe puis l'ouvre : un clic, pas de formulaire. */
  protected creer(bureau: string): void {
    if (this.occupe()) return;
    this.occupe.set(true);
    this.erreur.set(null);
    this.erreurChargement.set(false);
    this.service.creer(bureau).subscribe({
      next: (d) => {
        this.occupe.set(false);
        void this.router.navigate(['/declarations', d.id]);
      },
      error: (e: unknown) => {
        this.occupe.set(false);
        this.erreur.set(erreurMetierDe(e));
      },
    });
  }
}
