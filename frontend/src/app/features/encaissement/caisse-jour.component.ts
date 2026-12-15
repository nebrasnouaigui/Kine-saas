import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { TranslatePipe } from '@ngx-translate/core';
import { Caisse, MODES_PAIEMENT } from '../../core/api/encaissement.models';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { ajouterJours, aujourdhuiCabinet } from '../../core/i18n/dates-cabinet';
import { FormatJourPipe } from '../../core/i18n/format-date.pipe';
import { DtPipe } from '../../shared/montant/dt.pipe';
import { EtatVideListeComponent } from '../../shared/ui/etat-vide-liste.component';
import { EncaissementService } from './encaissement.service';

/** Bornes acceptées par le contrat (`date` hors 2000..2100 : 400) : on les vérifie avant d'appeler le serveur. */
const JOUR_MIN = '2000-01-01';
const JOUR_MAX = '2100-12-31';
const FORMAT_JOUR = /^\d{4}-\d{2}-\d{2}$/;

/**
 * Caisse d'un jour (route /caisse, permission ENCAISSER ; la secrétaire la lit). Par défaut : aujourd'hui, jour du CABINET (jamais UTC).
 * Totaux par mode (espèces, chèque, virement) et total général calculés par le serveur ; chaque annulation s'affiche en négatif le jour où elle est
 * saisie. Un clic pour changer de jour (précédent, suivant, aujourd'hui) ou un sélecteur de date. Une réponse tardive d'un jour abandonné est ignorée.
 */
@Component({
  selector: 'app-caisse-jour',
  imports: [ErreurMetierComponent, EtatVideListeComponent, DtPipe, FormatJourPipe, MatButtonModule, MatProgressBarModule, TranslatePipe],
  template: `
    <h1 data-testid="caisse-titre">{{ 'caisse.titre' | translate }}</h1>

    <div class="jour" role="group" [attr.aria-label]="'caisse.jour' | translate">
      <button mat-stroked-button type="button" (click)="decaler(-1)" data-testid="caisse-precedent">{{ 'caisse.precedent' | translate }}</button>
      <label class="champ-date">
        <span>{{ 'caisse.jour' | translate }}</span>
        <input type="date" [value]="jour()" [min]="min" [max]="max" (change)="choisir($any($event.target).value)" data-testid="caisse-date" />
      </label>
      <button mat-stroked-button type="button" (click)="decaler(1)" data-testid="caisse-suivant">{{ 'caisse.suivant' | translate }}</button>
      <button mat-stroked-button type="button" (click)="aujourdhui()" data-testid="caisse-aujourdhui">{{ 'caisse.aujourdhui' | translate }}</button>
    </div>
    @if (dateInvalide()) {
      <p class="erreur" role="alert" data-testid="caisse-date-erreur">{{ 'caisse.dateInvalide' | translate }}</p>
    }

    @if (chargement()) {
      <mat-progress-bar mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="caisse-chargement" />
    }
    @if (erreur(); as e) {
      <app-erreur-metier [erreur]="e" testid="caisse-erreur" />
      <button mat-button type="button" (click)="charger()" data-testid="caisse-reessayer">{{ 'common.reessayer' | translate }}</button>
    }

    <div aria-live="polite" data-testid="caisse-resultat">
      @if (caisse(); as c) {
        <p class="date-caisse" data-testid="caisse-date-affichee">{{ c.date | formatJour }}</p>
        <section class="totaux" [attr.aria-label]="'caisse.totaux' | translate">
          <h2>{{ 'caisse.totaux' | translate }}</h2>
          <dl>
            @for (m of modes; track m) {
              <div>
                <dt>{{ 'mode.' + m | translate }}</dt>
                <dd class="montant" [attr.data-testid]="'caisse-total-' + m">{{ c.totauxParMode[m] | dt }}</dd>
              </div>
            }
            <div class="general">
              <dt>{{ 'caisse.total' | translate }}</dt>
              <dd class="montant" data-testid="caisse-total-general">{{ c.totalGeneralMillimes | dt }}</dd>
            </div>
          </dl>
        </section>

        @if (c.lignes.length === 0) {
          <app-etat-vide-liste code="CAISSE_JOUR" />
        } @else {
          <ul class="lignes">
            @for (l of c.lignes; track l.paiement.id) {
              <li [attr.data-testid]="'caisse-ligne-' + l.paiement.id" [class.annulation]="l.paiement.type === 'ANNULATION'">
                <span class="patient">{{ l.patient.prenom }} {{ l.patient.nom }}</span>
                <span>{{ 'mode.' + l.paiement.mode | translate }}</span>
                @if (l.paiement.type === 'ANNULATION') {
                  <span class="etiquette">{{ 'caisse.annulation' | translate }}</span>
                }
                <span class="montant">{{ (l.paiement.type === 'ANNULATION' ? -l.paiement.montantMillimes : l.paiement.montantMillimes) | dt }}</span>
              </li>
            }
          </ul>
        }
      }
    </div>
  `,
  styles: `
    :host { display: block; padding: 1rem; max-inline-size: 50rem; }
    .jour { display: flex; flex-wrap: wrap; align-items: end; gap: 0.5rem; margin-block-end: 1rem; }
    .jour button { min-block-size: 2.75rem; }
    .champ-date { display: grid; gap: 0.15rem; }
    .champ-date input { min-block-size: 2.75rem; padding-inline: 0.5rem; font: inherit; }
    .totaux { border: 1px solid var(--mat-sys-outline-variant); border-radius: 0.5rem; padding: 0 1rem 1rem; margin-block-end: 1rem; }
    .totaux dl { display: grid; gap: 0.3rem; margin: 0; }
    .totaux div { display: flex; justify-content: space-between; gap: 1rem; }
    .totaux dd { margin: 0; }
    .general { font-weight: 700; font-size: 1.2rem; border-block-start: 2px solid currentColor; padding-block-start: 0.4rem; }
    .montant { font-variant-numeric: tabular-nums; unicode-bidi: isolate; direction: ltr; }
    .lignes { list-style: none; margin: 0; padding: 0; display: grid; gap: 0.25rem; }
    .lignes li { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 0.5rem 1rem; padding-block: 0.4rem; border-block-end: 1px solid var(--mat-sys-outline-variant); }
    .lignes .patient { flex: 1; }
    .lignes .annulation { color: var(--mat-sys-error); }
    .etiquette { padding: 0.1rem 0.6rem; border-radius: 1rem; background: var(--mat-sys-tertiary-container); color: var(--mat-sys-on-tertiary-container); }
    .erreur { color: var(--mat-sys-error); }
  `,
})
export class CaisseJourComponent {
  private readonly service = inject(EncaissementService);
  private readonly cabinet = inject(CabinetStore);
  protected readonly modes = MODES_PAIEMENT;
  protected readonly min = JOUR_MIN;
  protected readonly max = JOUR_MAX;

  protected readonly jour = signal(aujourdhuiCabinet(this.cabinet.fuseau()));
  protected readonly caisse = signal<Caisse | null>(null);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<ErreurMetier | null>(null);
  protected readonly dateInvalide = signal(false);
  /** Numéro de la dernière requête : une réponse plus ancienne est ignorée. */
  private sequence = 0;

  constructor() {
    this.charger();
  }

  protected choisir(valeur: string): void {
    if (!FORMAT_JOUR.test(valeur) || valeur < JOUR_MIN || valeur > JOUR_MAX) {
      this.dateInvalide.set(true);
      return;
    }
    this.dateInvalide.set(false);
    this.jour.set(valeur);
    this.charger();
  }

  protected decaler(n: number): void {
    this.choisir(ajouterJours(this.jour(), n));
  }

  protected aujourdhui(): void {
    this.choisir(aujourdhuiCabinet(this.cabinet.fuseau()));
  }

  protected charger(): void {
    const numero = ++this.sequence;
    this.chargement.set(true);
    this.erreur.set(null);
    this.service.caisse(this.jour()).subscribe({
      next: (c) => {
        if (numero !== this.sequence) return;
        this.chargement.set(false);
        this.caisse.set(c);
      },
      error: (e: unknown) => {
        if (numero !== this.sequence) return;
        this.chargement.set(false);
        this.caisse.set(null);
        this.erreur.set(erreurMetierDe(e));
      },
    });
  }
}
