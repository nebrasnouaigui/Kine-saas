import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialog, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { TranslatePipe } from '@ngx-translate/core';
import { RendezVous } from '../../core/api/agenda.models';
import { erreurMetierDe, ErreurMetier } from '../../core/erreurs/erreur-metier';
import { AuthService } from '../../core/auth/auth.service';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { PecResume, pecVerrouillee } from '../../core/api/pec.models';
import { horsAccordDe } from '../prise-en-charge/erreurs-pec';
import { HorsAccordDialogComponent, HorsAccordDialogData } from '../prise-en-charge/hors-accord-dialog.component';
import { PecService } from '../prise-en-charge/pec.service';
import { AgendaService } from './agenda.service';

export interface RattacherRdvDialogData {
  rdv: RendezVous;
}

/**
 * Rattacher UN rendez-vous à une PEC du patient, y compris après la séance (S4-19) : liste des PEC non verrouillées du patient, aucun choix
 * d'office, PUT /rendez-vous/{id}/pec. Si le rattachement d'une séance déjà faite dépasse l'accord : dialogue « hors accord » puis même requête
 * avec confirmerHorsAccord. Accord en attente : rattaché sans confirmation (« sans accord » à l'affichage). Résultat : le rendez-vous à jour.
 */
@Component({
  selector: 'app-rattacher-rdv-dialog',
  imports: [ErreurMetierComponent, MatButtonModule, MatDialogModule, MatProgressBarModule, TranslatePipe],
  template: `
    <h2 mat-dialog-title data-testid="rattacher-rdv-titre">{{ 'rattachement.rdv.titre' | translate }}</h2>
    <mat-dialog-content>
      @if (enCours()) {
        <mat-progress-bar mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="rattacher-rdv-chargement" />
      }
      @if (chargee()) {
        @if (candidates().length === 0) {
          <p data-testid="rattacher-rdv-aucune">{{ 'rattachement.rdv.aucune' | translate }}</p>
        } @else {
          <p>{{ 'rattachement.rdv.aide' | translate }}</p>
          <ul class="pecs" role="radiogroup" [attr.aria-label]="'pec.titre' | translate">
            @for (p of candidates(); track p.id) {
              <li>
                <label class="pec" [class.coche]="choix() === p.id" [attr.data-testid]="'rattacher-rdv-option-' + p.id">
                  <input type="radio" name="pec" [checked]="choix() === p.id" (change)="choix.set(p.id)" [attr.data-testid]="'rattacher-rdv-radio-' + p.id" />
                  <span dir="ltr">{{ 'rattachement.rdv.option' | translate: { code: p.code } }}</span>
                </label>
              </li>
            }
          </ul>
        }
      }
      @if (erreur(); as e) {
        <app-erreur-metier [erreur]="e" testid="rattacher-rdv-erreur" />
      }
    </mat-dialog-content>
    <mat-dialog-actions>
      <button mat-button type="button" mat-dialog-close data-testid="rattacher-rdv-annuler">{{ 'common.annuler' | translate }}</button>
      <button mat-flat-button type="button" [disabled]="!choix() || enCours()" (click)="valider()" data-testid="rattacher-rdv-valider">{{ 'rattachement.rdv.valider' | translate }}</button>
    </mat-dialog-actions>
  `,
  styles: `
    .pecs { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: 0.5rem; }
    .pec { display: flex; align-items: center; gap: 0.6rem; min-block-size: 3rem; padding: 0.5rem 0.9rem; border: 1px solid var(--mat-sys-outline); border-radius: 0.5rem; cursor: pointer; }
    .pec.coche { background: var(--mat-sys-secondary-container); color: var(--mat-sys-on-secondary-container); font-weight: 600; }
    .erreur { color: var(--mat-sys-error); font-weight: 600; }
  `,
})
export class RattacherRdvDialogComponent {
  protected readonly data = inject<RattacherRdvDialogData>(MAT_DIALOG_DATA);
  private readonly ref = inject<MatDialogRef<RattacherRdvDialogComponent, RendezVous>>(MatDialogRef);
  private readonly agenda = inject(AgendaService);
  private readonly pecs = inject(PecService);
  private readonly dialog = inject(MatDialog);
  private readonly auth = inject(AuthService);

  protected readonly liste = signal<PecResume[]>([]);
  protected readonly chargee = signal(false);
  protected readonly enCours = signal(true);
  protected readonly choix = signal<string | null>(null);
  protected readonly erreur = signal<ErreurMetier | null>(null);
  /** PEC déposées ou remboursées exclues : elles sont verrouillées (409 PEC_VERROUILLEE). */
  protected readonly candidates = computed(() => this.liste().filter((p) => !pecVerrouillee(p.statutCycle)));

  constructor() {
    this.pecs.lister(this.data.rdv.patient.id).subscribe({
      next: (l) => {
        this.liste.set(l);
        this.chargee.set(true);
        this.enCours.set(false);
      },
      error: (e: unknown) => {
        this.erreur.set(erreurMetierDe(e));
        this.chargee.set(true);
        this.enCours.set(false);
      },
    });
  }

  protected valider(): void {
    const pecId = this.choix();
    if (pecId && !this.enCours()) this.envoyer(pecId, false);
  }

  private envoyer(pecId: string, confirmer: boolean): void {
    this.enCours.set(true);
    this.erreur.set(null);
    this.agenda.rattacherRendezVous(this.data.rdv.id, pecId, this.data.rdv.version, confirmer).subscribe({
      next: (r) => this.ref.close(r),
      error: (e: unknown) => {
        this.enCours.set(false);
        const h = horsAccordDe(e);
        if (h) {
          this.dialog
            .open<HorsAccordDialogComponent, HorsAccordDialogData, boolean>(HorsAccordDialogComponent, { data: { nbHorsAccord: h.nbHorsAccord } })
            .afterClosed()
            .subscribe((oui) => {
              // U3a.3 : seul le kiné peut confirmer ; jamais de confirmerHorsAccord envoyé par une secrétaire.
              if (oui && this.auth.a('PRISE_EN_CHARGE_ECRIRE')) this.envoyer(pecId, true);
            });
          return;
        }
        this.erreur.set(erreurMetierDe(e, { raisons: { VERSION_CONFLICT: 'RENDEZ_VOUS' } }));
      },
    });
  }
}
