import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialogModule, MatDialogRef, MAT_DIALOG_DATA } from '@angular/material/dialog';
import { TranslatePipe } from '@ngx-translate/core';
import { ComptagePipe } from '../../core/i18n/comptage.pipe';
import { problemeDe } from '../../core/api/erreur.util';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { FacturationPec, FacturePec } from '../../core/api/facture-pec.models';
import { DtPipe } from '../../shared/montant/dt.pipe';
import { FacturePecService } from './facture-pec.service';
import { SeancesExcluesComponent } from './seances-exclues.component';

export interface GenererFacturePecDialogData {
  pecId: string;
  /** Aperçu AFFICHÉ au kiné : le nombre et le total envoyés sont lus de lui, jamais recalculés. */
  apercu: FacturationPec;
}

/**
 * Résultat : la facture (générée ou déjà existante) ; ou `relire` = le serveur a refusé (409 : liste de séances changée, accord, tarif, PEC verrouillée...),
 * l'appelant relit l'aperçu et explique. Fermeture sans valeur = abandon.
 */
export type GenererFacturePecDialogResultat = { facture: FacturePec; dejaGeneree: boolean } | { relire: string; raison?: string };

/**
 * Confirmation de la génération de la facture CNAM d'une PEC (S6b-1, S6b-2). Montre ce qui sera facturé (nombre de séances, totaux) puis envoie
 * {nbSeances, totalTtcMillimes} de l'aperçu : si la liste a changé entre-temps, le serveur répond 409 LISTE_SEANCES_CHANGEE et rien n'est écrit.
 * Idempotent : redemander ouvre la même facture, sans consommer de numéro.
 */
@Component({
  selector: 'app-generer-facture-pec-dialog',
  imports: [ComptagePipe, DtPipe, ErreurMetierComponent, MatButtonModule, MatDialogModule, SeancesExcluesComponent, TranslatePipe],
  template: `
    <h2 mat-dialog-title data-testid="generer-titre">{{ 'facturePec.generation.titre' | translate }}</h2>
    <mat-dialog-content>
      <p>
        {{ 'facturePec.generation.pec' | translate }} <strong data-testid="generer-pec"><bdi dir="ltr">{{ data.apercu.pecCode }}</bdi></strong>
      </p>
      <div aria-live="polite" data-testid="generer-resume">
        <dl class="totaux">
          <div><dt>{{ 'facturePec.generation.nbSeances' | translate }}</dt><dd data-testid="generer-nb"><bdi dir="ltr">{{ data.apercu.seancesFacturables.length }}</bdi></dd></div>
          <div><dt>{{ 'facture.totalHt' | translate }}</dt><dd data-testid="generer-ht"><bdi dir="ltr">{{ data.apercu.totalHtMillimes | dt }}</bdi></dd></div>
          <div><dt>{{ 'facture.tva' | translate }}</dt><dd data-testid="generer-tva"><bdi dir="ltr">{{ data.apercu.totalTvaMillimes | dt }}</bdi></dd></div>
          <div class="ttc"><dt>{{ 'facture.totalTtc' | translate }}</dt><dd data-testid="generer-ttc"><bdi dir="ltr">{{ data.apercu.totalTtcMillimes | dt }}</bdi></dd></div>
        </dl>
        @if (data.apercu.planifiees > 0) {
          <p class="attention" role="status" data-testid="generer-avertissement-restantes">{{ ('facturePec.restantesAvertissement' | comptage: data.apercu.planifiees) | translate: { n: data.apercu.planifiees } }}</p>
        }
      </div>
      @if (data.apercu.seancesNonFacturables.length) {
        <!-- U3b.5 : chaque séance exclue dit pourquoi et ce que cela change pour le patient. -->
        <section class="exclues" data-testid="generer-exclues" [attr.aria-label]="'facturePec.generation.exclues' | translate">
          <h3>{{ 'facturePec.generation.exclues' | translate }}</h3>
          <app-seances-exclues [seances]="data.apercu.seancesNonFacturables" testid="generer-exclue" />
        </section>
      }
      @if (data.apercu.essai) {
        <p class="attention" role="status" data-testid="generer-mode-essai">{{ 'facturePec.modeEssai' | translate }}</p>
      }
      <p class="aide" data-testid="generer-aide">{{ 'facturePec.generation.aide' | translate }}</p>
      <div aria-live="polite">
        @if (erreur(); as e) {
          <app-erreur-metier [erreur]="e" testid="generer-erreur" />
        }
      </div>
    </mat-dialog-content>
    <mat-dialog-actions>
      <button mat-button type="button" (click)="ref.close()" data-testid="generer-annuler">{{ 'facturePec.generation.abandonner' | translate }}</button>
      <button mat-flat-button type="button" [disabled]="enCours()" (click)="confirmer()" data-testid="generer-confirmer">{{ 'facturePec.generation.confirmer' | translate }}</button>
    </mat-dialog-actions>
  `,
  styles: `
    .aide { opacity: 0.85; }
    .attention { padding: 0.5rem 0.75rem; border-radius: 0.5rem; border-inline-start: 6px solid; background: var(--mat-sys-tertiary-container); color: var(--mat-sys-on-tertiary-container); }
    .erreur { color: var(--mat-sys-error); }
    .exclues h3 { margin-block: var(--kine-espace-3) var(--kine-espace-2); font-size: 1rem; }
    .totaux { max-inline-size: 22rem; margin: 0; }
    .totaux div { display: flex; justify-content: space-between; gap: 1rem; padding-block: 0.15rem; }
    .totaux dt { font-weight: 600; }
    .totaux dd { margin: 0; font-variant-numeric: tabular-nums; }
    .totaux .ttc { font-weight: 700; border-block-start: 2px solid currentColor; margin-block-start: 0.25rem; padding-block-start: 0.4rem; }
    mat-dialog-actions button { min-block-size: 2.75rem; }
  `,
})
export class GenererFacturePecDialogComponent {
  protected readonly data = inject<GenererFacturePecDialogData>(MAT_DIALOG_DATA);
  protected readonly ref = inject<MatDialogRef<GenererFacturePecDialogComponent, GenererFacturePecDialogResultat>>(MatDialogRef);
  private readonly service = inject(FacturePecService);
  protected readonly enCours = signal(false);
  protected readonly erreur = signal<ErreurMetier | null>(null);

  protected confirmer(): void {
    if (this.enCours()) return;
    this.enCours.set(true);
    this.erreur.set(null);
    const a = this.data.apercu;
    this.service.generer(this.data.pecId, { nbSeances: a.seancesFacturables.length, totalTtcMillimes: a.totalTtcMillimes }).subscribe({
      next: (r) => this.ref.close(r),
      error: (e: unknown) => {
        this.enCours.set(false);
        // Un refus métier (409) rend l'aperçu périmé : l'appelant le relit et l'explique (rien n'a été écrit).
        if (e instanceof HttpErrorResponse && e.status === 409) {
          const raison = (problemeDe(e) as { raison?: unknown } | null)?.raison; // ACCORD_REQUIS : EN_ATTENTE ou REFUSEE
          this.ref.close(typeof raison === 'string' ? { relire: problemeDe(e)?.code ?? 'UNKNOWN', raison } : { relire: problemeDe(e)?.code ?? 'UNKNOWN' });
          return;
        }
        this.erreur.set(erreurMetierDe(e));
      },
    });
  }
}
