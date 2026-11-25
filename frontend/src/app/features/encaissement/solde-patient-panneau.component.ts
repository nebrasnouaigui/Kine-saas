import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { SoldePatient } from '../../core/api/encaissement.models';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { DtPipe } from '../../shared/montant/dt.pipe';
import { EncaissementService } from './encaissement.service';

/**
 * Panneau « montant non payé » de la fiche patient (permission ENCAISSER, vérifiée par la fiche : le serveur reste l'autorité). Total non payé,
 * nombre d'encaissements impayés, séances à encaisser (EFFECTUE sans créance ouverte, montant inconnu), et signal « part CNAM à régulariser ».
 * Un patient sans PEC n'a aucun message CNAM : le signal n'apparaît que si le serveur le compte.
 */
@Component({
  selector: 'app-solde-patient-panneau',
  imports: [ErreurMetierComponent, DtPipe, MatButtonModule, RouterLink, TranslatePipe],
  template: `
    <section class="carte" data-testid="solde-panneau" [attr.aria-label]="'solde.titre' | translate">
      <h2>{{ 'solde.titre' | translate }}</h2>
      <div aria-live="polite">
        @if (erreur(); as e) {
      <app-erreur-metier [erreur]="e" testid="solde-erreur" />
      <button mat-button type="button" (click)="charger()" data-testid="solde-reessayer">{{ 'common.reessayer' | translate }}</button>
    }
        @if (solde(); as s) {
          <dl>
            <dt>{{ 'solde.total' | translate }}</dt>
            <dd class="montant total" data-testid="solde-total">{{ s.totalNonPayeMillimes | dt }}</dd>
            <dt>{{ 'solde.impayes' | translate }}</dt>
            <dd data-testid="solde-impayes">{{ s.encaissementsImpayes }}</dd>
            <dt>{{ 'solde.aEncaisser' | translate }}</dt>
            <dd data-testid="solde-a-encaisser">{{ s.seancesAEncaisser }}</dd>
            @if (s.encaissementsARegulariser > 0) {
              <dt>{{ 'solde.aRegulariser' | translate }}</dt>
              <dd data-testid="solde-a-regulariser">{{ s.encaissementsARegulariser }}</dd>
            }
          </dl>
          @if (s.totalNonPayeMillimes === 0 && s.encaissementsImpayes === 0 && s.seancesAEncaisser === 0) {
            <p data-testid="solde-aucun">{{ 'solde.aucun' | translate }}</p>
          }
          @if (s.encaissementsImpayes > 0) {
            <a mat-stroked-button routerLink="/impayes" [queryParams]="{ patientId: patientId() }" data-testid="solde-voir-impayes">{{ 'solde.voirImpayes' | translate }}</a>
          }
        }
      </div>
    </section>
  `,
  styles: `
    :host { display: block; }
    .carte { border: 1px solid var(--mat-sys-outline-variant); border-radius: 0.5rem; padding: 0 1rem 1rem; margin-block-end: 1rem; }
    dl { display: grid; grid-template-columns: minmax(10rem, max-content) 1fr; gap: 0.4rem 1.5rem; margin: 0 0 0.75rem; }
    dt { font-weight: 600; }
    dd { margin: 0; }
    .total { font-weight: 700; font-size: 1.15rem; }
    .montant { font-variant-numeric: tabular-nums; unicode-bidi: isolate; direction: ltr; }
    a { min-block-size: 2.75rem; }
    .erreur { color: var(--mat-sys-error); }
  `,
})
export class SoldePatientPanneauComponent {
  readonly patientId = input.required<string>();

  private readonly service = inject(EncaissementService);
  protected readonly solde = signal<SoldePatient | null>(null);
  protected readonly erreur = signal<ErreurMetier | null>(null);

  constructor() {
    effect(() => {
      this.patientId();
      untracked(() => this.charger());
    });
  }

  protected charger(): void {
    this.erreur.set(null);
    this.service.solde(this.patientId()).subscribe({
      next: (s) => this.solde.set(s),
      error: (e: unknown) => {
        this.solde.set(null);
        this.erreur.set(erreurMetierDe(e));
      },
    });
  }
}
