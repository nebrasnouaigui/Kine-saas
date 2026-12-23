import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialog, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { TranslatePipe } from '@ngx-translate/core';
import { ComptagePipe } from '../../core/i18n/comptage.pipe';
import { SerieResume } from '../../core/api/agenda.models';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { AuthService } from '../../core/auth/auth.service';
import { Pec } from '../../core/api/pec.models';
import { PraticiensService, nomPraticien } from '../../core/api/praticiens.service';
import { FormatJourPipe } from '../../core/i18n/format-date.pipe';
import { AgendaService } from '../agenda/agenda.service';
import { horsAccordDe } from './erreurs-pec';
import { HorsAccordDialogComponent, HorsAccordDialogData } from './hors-accord-dialog.component';
import { PecService } from './pec.service';

export interface RattacherSerieDialogData {
  pec: Pec;
}

/**
 * Rattacher une série à la PEC, y compris des séances DÉJÀ FAITES (S4-19) : liste des séries du patient qui ont des rendez-vous sans PEC
 * (GET /series?patientId=), choix, POST /pec/{id}/rattachements. Accord en attente : jamais « hors accord » (signal « sans accord »
 * seulement). Vrai dépassement : 409 HORS_ACCORD_CONFIRMATION_REQUISE, dialogue de confirmation avec le nombre de séances, puis la même
 * requête rejouée avec confirmerHorsAccord. Aucune comparaison avec la date de la PEC. Résultat : la PEC avec ses compteurs à jour.
 */
@Component({
  selector: 'app-rattacher-serie-dialog',
  imports: [ComptagePipe, ErreurMetierComponent, FormatJourPipe, MatButtonModule, MatDialogModule, MatProgressBarModule, TranslatePipe],
  template: `
    <h2 mat-dialog-title data-testid="rattacher-serie-titre">{{ 'rattachement.serie.titre' | translate: { code: data.pec.code } }}</h2>
    <mat-dialog-content>
      @if (enCours()) {
        <mat-progress-bar mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="rattacher-serie-chargement" />
      }
      @if (chargee()) {
        @if (candidates().length === 0) {
          <p data-testid="rattacher-serie-aucune">{{ 'rattachement.serie.aucune' | translate }}</p>
        } @else {
          <p>{{ 'rattachement.serie.aide' | translate }}</p>
          <ul class="series" role="radiogroup" [attr.aria-label]="'rattachement.serie.liste' | translate" data-testid="rattacher-serie-liste">
            @for (s of candidates(); track s.id) {
              <li>
                <label class="serie" [class.coche]="choix() === s.id" [attr.data-testid]="'rattacher-serie-option-' + s.id">
                  <input type="radio" name="serie" [checked]="choix() === s.id" (change)="choix.set(s.id)" [attr.data-testid]="'rattacher-serie-radio-' + s.id" />
                  <span>
                    {{ ('rattachement.serie.option' | comptage: s.nbRendezVous) | translate: { date: (s.dateDebut | formatJour), n: s.nbRendezVous, faites: s.nbEffectues, sansPec: s.nbSansPec } }}
                    @if (praticiens.plusieurs()) { <span class="praticien">({{ nom(s) }})</span> }
                  </span>
                </label>
              </li>
            }
          </ul>
        }
      }
      @if (erreur(); as e) {
        <app-erreur-metier [erreur]="e" testid="rattacher-serie-erreur" />
      }
    </mat-dialog-content>
    <mat-dialog-actions>
      <button mat-button type="button" mat-dialog-close data-testid="rattacher-serie-annuler">{{ 'common.annuler' | translate }}</button>
      <button mat-flat-button type="button" [disabled]="!choix() || enCours()" (click)="valider()" data-testid="rattacher-serie-valider">
        {{ 'rattachement.serie.valider' | translate }}
      </button>
    </mat-dialog-actions>
  `,
  styles: `
    .series { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: 0.5rem; }
    .serie { display: flex; align-items: center; gap: 0.6rem; min-block-size: 3rem; padding: 0.5rem 0.9rem; border: 1px solid var(--mat-sys-outline); border-radius: 0.5rem; cursor: pointer; }
    .serie.coche { background: var(--mat-sys-secondary-container); color: var(--mat-sys-on-secondary-container); font-weight: 600; }
    .praticien { opacity: 0.8; }
    .erreur { color: var(--mat-sys-error); font-weight: 600; }
  `,
})
export class RattacherSerieDialogComponent {
  protected readonly data = inject<RattacherSerieDialogData>(MAT_DIALOG_DATA);
  private readonly ref = inject<MatDialogRef<RattacherSerieDialogComponent, Pec>>(MatDialogRef);
  private readonly agenda = inject(AgendaService);
  private readonly pecs = inject(PecService);
  private readonly dialog = inject(MatDialog);
  private readonly auth = inject(AuthService);
  protected readonly praticiens = inject(PraticiensService);
  protected readonly nom = (s: SerieResume): string => nomPraticien(s.praticien);

  protected readonly series = signal<SerieResume[]>([]);
  protected readonly chargee = signal(false);
  protected readonly enCours = signal(true);
  protected readonly choix = signal<string | null>(null);
  protected readonly erreur = signal<ErreurMetier | null>(null);
  /** Séries qui ont encore des rendez-vous sans PEC (les autres n'ont rien à rattacher). */
  protected readonly candidates = computed(() => this.series().filter((s) => s.nbSansPec > 0));

  constructor() {
    this.praticiens.charger();
    this.agenda.listerSeries(this.data.pec.patient.id).subscribe({
      next: (l) => {
        this.series.set(l);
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
    const serieId = this.choix();
    if (!serieId || this.enCours()) return;
    this.envoyer(serieId, false);
  }

  private envoyer(serieId: string, confirmer: boolean): void {
    this.enCours.set(true);
    this.erreur.set(null);
    this.pecs.rattacherSerie(this.data.pec.id, serieId, confirmer).subscribe({
      next: (p) => this.ref.close(p),
      error: (e: unknown) => {
        this.enCours.set(false);
        const h = horsAccordDe(e);
        if (h) {
          this.dialog
            .open<HorsAccordDialogComponent, HorsAccordDialogData, boolean>(HorsAccordDialogComponent, { data: { nbHorsAccord: h.nbHorsAccord } })
            .afterClosed()
            .subscribe((oui) => {
              // U3a.3 : confirmer exige PRISE_EN_CHARGE_ECRIRE ; jamais de confirmerHorsAccord pour qui ne l'a pas.
              if (oui && this.auth.a('PRISE_EN_CHARGE_ECRIRE')) this.envoyer(serieId, true);
            });
          return;
        }
        this.erreur.set(erreurMetierDe(e, { raisons: { VERSION_CONFLICT: 'RENDEZ_VOUS' } }));
      },
    });
  }
}
