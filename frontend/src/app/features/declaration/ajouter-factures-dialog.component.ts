import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { ADeclarer, Declaration, MAX_FACTURES_PAR_AJOUT, MAX_FACTURES_PAR_DECLARATION } from '../../core/api/declaration.models';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { ComptagePipe } from '../../core/i18n/comptage.pipe';
import { FormatJourPipe } from '../../core/i18n/format-date.pipe';
import { DtPipe } from '../../shared/montant/dt.pipe';
import { NumeroDocumentComponent } from '../../shared/numero-document/numero-document.component';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { StatutBadgeComponent } from '../../shared/ui/statut-badge.component';
import { DeclarationService } from './declaration.service';

export interface AjouterFacturesDialogData {
  declaration: Declaration;
}

/**
 * Ajouter des factures à un BROUILLON (L1.2, L1.4). Propose les factures à déclarer du BUREAU de la déclaration (jamais une facture d'un autre bureau, d'essai, annulée, hors CNAM ou déjà
 * déclarée : le serveur filtre, le front ne recalcule rien). Bornes : 50 factures par ajout, 200 par déclaration (la sélection s'arrête au plus petit des deux, la raison est écrite).
 * « Ajouter » dit ce qu'il fait (« Ajouter 2 factures ») et reste désactivé avec sa raison tant que rien n'est choisi. Résultat : la déclaration à jour ; fermeture sans valeur = abandon.
 * Un refus (BUREAU_DIFFERENT, FACTURE_DEJA_DECLAREE...) s'affiche ICI, au plus près de la cause, avec son moyen de se débloquer ; la sélection est conservée.
 */
@Component({
  selector: 'app-ajouter-factures-dialog',
  imports: [ComptagePipe, DtPipe, ErreurMetierComponent, FormatJourPipe, MatButtonModule, MatDialogModule, MatProgressBarModule, NumeroDocumentComponent, RouterLink, StatutBadgeComponent, TranslatePipe],
  template: `
    <h2 mat-dialog-title data-testid="ajout-titre">{{ 'declaration.ajout.titre' | translate }}</h2>
    <mat-dialog-content>
      <p class="aide" data-testid="ajout-aide">{{ 'declaration.ajout.aide' | translate: { bureau: data.declaration.bureauCnam } }}</p>
      @if (chargement()) {
        <mat-progress-bar mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="ajout-chargement" />
      }
      @if (erreurChargement(); as e) {
        <app-erreur-metier [erreur]="e" testid="ajout-chargement-erreur" />
        <button mat-button type="button" (click)="charger()" data-testid="ajout-reessayer">{{ 'common.reessayer' | translate }}</button>
      }
      @if (propositions(); as p) {
        @if (p.items.length === 0) {
          @if (p.modeEssai) {
            <p class="bandeau info" role="status" data-testid="ajout-mode-essai">{{ 'declaration.ajout.videEssai' | translate }}</p>
          } @else {
            <p data-testid="ajout-vide">{{ 'declaration.ajout.vide' | translate: { bureau: data.declaration.bureauCnam } }}</p>
          }
        } @else {
          <div class="outils">
            <button mat-stroked-button type="button" (click)="toutBasculer()" data-testid="ajout-tout">
              {{ (toutCoche() ? 'declaration.ajout.toutDeselectionner' : 'declaration.ajout.toutSelectionner') | translate }}
            </button>
            <span class="selection" aria-live="polite" data-testid="ajout-selection">{{ ('declaration.ajout.selection' | comptage: choisies().length) | translate: { n: choisies().length } }}</span>
          </div>
          @if (p.items.length > maxAjout) {
            <p class="note" data-testid="ajout-limite">{{ 'declaration.ajout.limite' | translate: { n: maxAjout } }}</p>
          }
          @if (capacite() < maxAjout) {
            <p class="note" data-testid="ajout-capacite">{{ 'declaration.ajout.capacite' | translate: { n: capacite() } }}</p>
          }
          <ul class="liste">
            @for (i of p.items; track i.factureId) {
              <li class="ligne" [attr.data-testid]="'ajout-ligne-' + i.factureId">
                <label class="choix">
                  <input type="checkbox" [checked]="choisiesSet().has(i.factureId)" [disabled]="!peutCocher(i.factureId)" (change)="basculer(i.factureId)"
                    [attr.aria-label]="'declaration.ajout.choisirLabel' | translate: { numero: i.numeroAffiche, client: i.clientNom }" [attr.data-testid]="'ajout-facture-' + i.factureId" />
                  <span class="corps">
                    <strong>{{ i.clientNom }}</strong>
                    <span class="meta">
                      <bdi dir="ltr">{{ i.pecCode }}</bdi>
                      <app-numero-document [numero]="i.numeroAffiche" />
                      <span>{{ i.dateEmission | formatJour }}</span>
                      <span>{{ ('declaration.aDeclarer.seances' | comptage: i.nbSeances) | translate: { n: i.nbSeances } }}</span>
                    </span>
                  </span>
                  <span class="droite">
                    <bdi dir="ltr" class="montant">{{ i.totalTtcMillimes | dt }}</bdi>
                    @if (i.enAlerte) {
                      <app-statut-badge libelleCle="declaration.ajout.alerte" nuance="attention" code="EN_ALERTE" />
                    }
                  </span>
                </label>
              </li>
            }
          </ul>
        }
        @if (p.nbAutreBureau) {
          <p class="note" data-testid="ajout-autre-bureau">
            {{ ('declaration.ajout.autreBureau' | comptage: p.nbAutreBureau) | translate: { n: p.nbAutreBureau } }}
            <a [routerLink]="['/declarations', 'a-declarer']" data-testid="ajout-voir-a-declarer">{{ 'declaration.ajout.voirADeclarer' | translate }}</a>
          </p>
        }
      }
      <div aria-live="polite">
        @if (erreur(); as e) {
          <app-erreur-metier [erreur]="e" testid="ajout-erreur" />
        }
      </div>
    </mat-dialog-content>
    <mat-dialog-actions>
      <button mat-button type="button" (click)="ref.close()" data-testid="ajout-abandonner">{{ 'declaration.ajout.abandonner' | translate }}</button>
      @if (propositions()?.items?.length) {
        <span class="validation">
          <button mat-flat-button type="button" [disabled]="enCours() || choisies().length === 0" [attr.aria-describedby]="choisies().length === 0 ? 'ajout-raison' : null" (click)="confirmer()" data-testid="ajout-confirmer">
            {{ ('declaration.ajout.confirmer' | comptage: choisies().length) | translate: { n: choisies().length } }}
          </button>
          @if (choisies().length === 0) {
            <span class="raison" id="ajout-raison" data-testid="ajout-raison">{{ 'declaration.ajout.choisir' | translate }}</span>
          }
        </span>
      }
    </mat-dialog-actions>
  `,
  styles: `
    .aide { margin-block-start: 0; color: var(--kine-texte-secondaire); }
    .outils { display: flex; flex-wrap: wrap; align-items: center; gap: var(--kine-espace-2) var(--kine-espace-3); margin-block-end: var(--kine-espace-2); }
    .selection { font-weight: 600; }
    .note { margin-block: var(--kine-espace-2); color: var(--kine-texte-secondaire); font-size: var(--kine-texte-petit); }
    .bandeau { padding: var(--kine-espace-3); border-radius: var(--kine-rayon); border-inline-start: 4px solid; }
    .info { background: var(--kine-cours-fond); color: var(--kine-cours-texte); }
    .liste { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--kine-espace-2); }
    .ligne { border: 1px solid var(--kine-separateur); border-radius: var(--kine-rayon); }
    .choix { display: flex; flex-wrap: wrap; align-items: center; gap: var(--kine-espace-2) var(--kine-espace-3); padding: var(--kine-espace-2) var(--kine-espace-3); min-block-size: var(--kine-cible); cursor: pointer; }
    .choix input { inline-size: 1.5rem; block-size: 1.5rem; flex: none; }
    .corps { display: grid; gap: var(--kine-espace-1); flex: 1; min-inline-size: 12rem; }
    .meta { display: flex; flex-wrap: wrap; gap: var(--kine-espace-1) var(--kine-espace-3); color: var(--kine-texte-secondaire); font-size: var(--kine-texte-petit); }
    .droite { display: flex; flex-wrap: wrap; align-items: center; gap: var(--kine-espace-2); }
    .montant { font-variant-numeric: tabular-nums; unicode-bidi: isolate; font-weight: 600; }
    .validation { display: flex; flex-direction: column; align-items: flex-end; gap: var(--kine-espace-1); }
    .raison { font-size: var(--kine-texte-petit); color: var(--kine-neutre-texte); }
    mat-dialog-actions button { min-block-size: var(--kine-cible); }
  `,
})
export class AjouterFacturesDialogComponent {
  protected readonly data = inject<AjouterFacturesDialogData>(MAT_DIALOG_DATA);
  protected readonly ref = inject<MatDialogRef<AjouterFacturesDialogComponent, Declaration>>(MatDialogRef);
  private readonly service = inject(DeclarationService);

  protected readonly maxAjout = MAX_FACTURES_PAR_AJOUT;
  protected readonly propositions = signal<ADeclarer | null>(null);
  protected readonly chargement = signal(false);
  protected readonly erreurChargement = signal<ErreurMetier | null>(null);
  protected readonly erreur = signal<ErreurMetier | null>(null);
  protected readonly enCours = signal(false);
  private readonly selection = signal<ReadonlySet<string>>(new Set());
  protected readonly choisiesSet = this.selection;

  /** Place restante dans la déclaration (borne de 200 factures). */
  protected readonly capacite = computed(() => Math.max(0, MAX_FACTURES_PAR_DECLARATION - this.data.declaration.resume.nbFactures));
  /** Au plus grand : 50 par ajout, sans dépasser la place restante. */
  private readonly plafond = computed(() => Math.min(MAX_FACTURES_PAR_AJOUT, this.capacite()));
  /** Identifiants choisis, dans l'ordre de la liste (le corps de la requête est stable). */
  protected readonly choisies = computed(() => (this.propositions()?.items ?? []).map((i) => i.factureId).filter((id) => this.selection().has(id)));
  protected readonly toutCoche = computed(() => {
    const n = Math.min(this.propositions()?.items.length ?? 0, this.plafond());
    return n > 0 && this.choisies().length === n;
  });

  constructor() {
    this.charger();
  }

  protected charger(): void {
    this.chargement.set(true);
    this.erreurChargement.set(null);
    this.service.proposees(this.data.declaration.id).subscribe({
      next: (p) => {
        this.chargement.set(false);
        this.propositions.set(p);
      },
      error: (e: unknown) => {
        this.chargement.set(false);
        this.erreurChargement.set(erreurMetierDe(e));
      },
    });
  }

  protected peutCocher(id: string): boolean {
    return this.selection().has(id) || this.selection().size < this.plafond();
  }

  protected basculer(id: string): void {
    const suivante = new Set(this.selection());
    if (suivante.has(id)) suivante.delete(id);
    else if (suivante.size < this.plafond()) suivante.add(id);
    this.selection.set(suivante);
  }

  protected toutBasculer(): void {
    if (this.toutCoche()) {
      this.selection.set(new Set());
      return;
    }
    this.selection.set(new Set((this.propositions()?.items ?? []).slice(0, this.plafond()).map((i) => i.factureId)));
  }

  protected confirmer(): void {
    if (this.enCours() || this.choisies().length === 0) return;
    this.enCours.set(true);
    this.erreur.set(null);
    this.service.ajouter(this.data.declaration.id, this.choisies()).subscribe({
      next: (d) => this.ref.close(d),
      error: (e: unknown) => {
        this.enCours.set(false);
        this.erreur.set(erreurMetierDe(e));
      },
    });
  }
}
