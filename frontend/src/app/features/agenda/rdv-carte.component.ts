import { Component, computed, inject, input, output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { RendezVous, STATUTS_RDV, StatutRendezVous } from '../../core/api/agenda.models';
import { PraticiensService, nomPraticien } from '../../core/api/praticiens.service';
import { AuthService } from '../../core/auth/auth.service';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { formaterHeure } from '../../core/i18n/dates-cabinet';
import { PecPastilleComponent } from '../prise-en-charge/pec-pastille.component';

export type ActionRdv =
  | { type: 'statut'; statut: StatutRendezVous; rdv: RendezVous }
  | { type: 'deplacer'; rdv: RendezVous }
  | { type: 'duree'; rdv: RendezVous }
  | { type: 'rattacher'; rdv: RendezVous }
  | { type: 'detacher'; rdv: RendezVous }
  | { type: 'encaisser'; rdv: RendezVous };

/** Hauteur minimale d'un bloc : proportionnelle à la durée (0,16 rem par minute : 30 min = 4,8 rem, 45 min = 7,2 rem). */
export const REM_PAR_MINUTE = 0.16;

/**
 * Un rendez-vous : heure de début ET durée, patient (lien vers la fiche), pastille de statut (texte, jamais la couleur seule),
 * praticien seulement s'il y en a plusieurs, actions réservées à AGENDA_ECRIRE. Le parent exécute les actions.
 */
@Component({
  selector: 'app-rdv-carte',
  imports: [MatButtonModule, PecPastilleComponent, RouterLink, TranslatePipe],
  template: `
    @let r = rdv();
    <article class="carte" [class.inactif]="!actif()" [attr.data-statut]="r.statut" [attr.data-duree]="r.dureeMinutes"
      [style.min-block-size.rem]="hauteur()" [attr.data-testid]="'rdv-' + r.id">
      <header>
        <span class="heure" [attr.data-testid]="'rdv-heure-' + r.id">{{ heure() }}</span>
        <span class="duree" [attr.data-testid]="'rdv-duree-' + r.id">{{ 'agenda.dureeMin' | translate: { n: r.dureeMinutes } }}</span>
        <span class="pastille" [class]="'pastille statut-' + r.statut" [attr.data-testid]="'rdv-statut-' + r.id">{{ statutCle() | translate }}</span>
      </header>
      @if (r.pec) {
        <div class="pec">
          <app-pec-pastille [pec]="r.pec" />
          @if (r.horsAccord) {
            <span class="signal hors" [attr.data-testid]="'rdv-hors-accord-' + r.id">{{ 'agenda.badge.horsAccord' | translate }}</span>
          } @else if (r.statut === 'EFFECTUE' && r.pec.statutAccord === 'EN_ATTENTE') {
            <span class="signal" [attr.data-testid]="'rdv-sans-accord-' + r.id">{{ 'agenda.badge.sansAccord' | translate }}</span>
          }
        </div>
      }
      @if (nomPatient()) {
        <a class="patient" [routerLink]="['/patients', r.patient.id]" [attr.data-testid]="'rdv-patient-' + r.id">{{ nomPatient() }}</a>
      } @else {
        <span class="patient indisponible" [attr.data-testid]="'rdv-patient-' + r.id">{{ 'audit.patient_indisponible' | translate }}</span>
      }
      @if (praticiens.plusieurs()) {
        <span class="praticien" [attr.data-testid]="'rdv-praticien-' + r.id">{{ nomPraticien(r.praticien) }}</span>
      }
      @if (r.statut === 'EFFECTUE' && auth.a('ENCAISSER')) {
        <div class="actions encaisser">
          <button mat-flat-button type="button" (click)="action.emit({ type: 'encaisser', rdv: r })" [attr.aria-label]="'agenda.actionLabel.encaisser' | translate: contexte()" [attr.data-testid]="'rdv-encaisser-' + r.id">{{ 'agenda.action.encaisser' | translate }}</button>
        </div>
      }
      @if (auth.a('AGENDA_ECRIRE')) {
        <div class="actions" role="group" [attr.aria-label]="'agenda.actions' | translate">
          @for (s of statuts(); track s) {
            <button mat-stroked-button type="button" (click)="action.emit({ type: 'statut', statut: s, rdv: r })" [attr.aria-label]="libelleAction('agenda.action.' + s) | translate: contexte()" [attr.data-testid]="'rdv-action-' + s + '-' + r.id">
              {{ 'agenda.action.' + s | translate }}
            </button>
          }
          @if (auth.a('PRISE_EN_CHARGE_LIRE')) {
            @if (r.pec) {
              <button mat-stroked-button type="button" (click)="action.emit({ type: 'detacher', rdv: r })" [attr.aria-label]="'rattachement.detacherLabel' | translate: contexte()" [attr.data-testid]="'rdv-detacher-' + r.id">{{ 'rattachement.detacher' | translate }}</button>
            } @else {
              <button mat-stroked-button type="button" (click)="action.emit({ type: 'rattacher', rdv: r })" [attr.aria-label]="'rattachement.actionLabel' | translate: contexte()" [attr.data-testid]="'rdv-rattacher-' + r.id">{{ 'rattachement.action' | translate }}</button>
            }
          }
          @if (actif()) {
            <button mat-stroked-button type="button" (click)="action.emit({ type: 'deplacer', rdv: r })" [attr.aria-label]="'agenda.actionLabel.deplacer' | translate: contexte()" [attr.data-testid]="'rdv-deplacer-' + r.id">{{ 'agenda.action.deplacer' | translate }}</button>
            <button mat-stroked-button type="button" (click)="action.emit({ type: 'duree', rdv: r })" [attr.aria-label]="'agenda.actionLabel.duree' | translate: contexte()" [attr.data-testid]="'rdv-modifier-duree-' + r.id">{{ 'agenda.action.duree' | translate }}</button>
          }
        </div>
      }
    </article>
  `,
  styles: `
    :host { display: block; }
    .carte { display: flex; flex-direction: column; gap: 0.25rem; box-sizing: border-box; padding: 0.5rem 0.75rem; border: 1px solid var(--mat-sys-outline-variant); border-inline-start-width: 6px; border-radius: 0.5rem; background: var(--mat-sys-surface-container-low); }
    .carte[data-statut='PLANIFIE'] { border-inline-start-color: var(--mat-sys-primary); }
    .carte[data-statut='EFFECTUE'] { border-inline-start-color: var(--mat-sys-tertiary); }
    .carte[data-statut='ABSENT'] { border-inline-start-color: var(--mat-sys-error); }
    .carte[data-statut='ANNULE'] { border-inline-start-color: var(--mat-sys-outline); }
    .inactif .patient { text-decoration: line-through; }
    header { display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem; }
    .heure { font-weight: 700; }
    .duree { opacity: 0.8; }
    .pastille { padding: 0.1rem 0.6rem; border-radius: 1rem; font-size: 0.8rem; background: var(--mat-sys-secondary-container); color: var(--mat-sys-on-secondary-container); }
    .statut-ABSENT { background: var(--mat-sys-error-container); color: var(--mat-sys-on-error-container); }
    .statut-ANNULE { background: var(--mat-sys-surface-variant); color: var(--mat-sys-on-surface-variant); }
    .patient { display: block; padding-block: 0.4rem; font-weight: 600; color: inherit; }
    .praticien { font-size: 0.85rem; opacity: 0.8; }
    .pec { display: flex; flex-wrap: wrap; align-items: center; gap: 0.4rem; }
    .signal { padding: 0.1rem 0.6rem; border-radius: 1rem; font-size: 0.8rem; background: var(--mat-sys-tertiary-container); color: var(--mat-sys-on-tertiary-container); }
    .signal.hors { background: var(--mat-sys-error-container); color: var(--mat-sys-on-error-container); font-weight: 700; }
    .actions { display: flex; flex-wrap: wrap; gap: 0.4rem; margin-block-start: auto; }
    .actions button { min-block-size: 2.5rem; }
  `,
})
export class RdvCarteComponent {
  readonly rdv = input.required<RendezVous>();
  readonly action = output<ActionRdv>();

  protected readonly auth = inject(AuthService);
  protected readonly praticiens = inject(PraticiensService);
  private readonly cabinet = inject(CabinetStore);
  protected readonly nomPraticien = nomPraticien;

  protected readonly nomPatient = computed(() => `${this.rdv().patient.nom ?? ''} ${this.rdv().patient.prenom ?? ''}`.trim());
  protected readonly contexte = computed(() => ({ patient: this.nomPatient(), heure: this.heure() }));
  protected readonly heure = computed(() => formaterHeure(this.rdv().debut, this.cabinet.fuseau()));
  protected readonly hauteur = computed(() => this.rdv().dureeMinutes * REM_PAR_MINUTE);
  protected readonly actif = computed(() => this.rdv().statut === 'PLANIFIE' || this.rdv().statut === 'EFFECTUE');
  protected libelleAction(cle: string): string {
    return cle.replace('agenda.action.', 'agenda.actionLabel.');
  }
  /** Un statut inconnu (futur serveur) reste affiché tel quel. */
  protected readonly statutCle = computed(() => ((STATUTS_RDV as readonly string[]).includes(this.rdv().statut) ? `statut.${this.rdv().statut}` : 'statut.INCONNU'));
  /** Statuts atteignables depuis le statut courant (corriger une erreur de saisie reste possible). */
  protected readonly statuts = computed<StatutRendezVous[]>(() =>
    (['EFFECTUE', 'ABSENT', 'ANNULE', 'PLANIFIE'] as const).filter((s) => s !== this.rdv().statut),
  );
}
