import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { FactureRef } from '../../core/api/encaissement.models';
import { Pec, formaterDt, pecVerrouillee } from '../../core/api/pec.models';
import { nomPraticien } from '../../core/api/praticiens.service';
import { AuthService } from '../../core/auth/auth.service';
import { ErreurMetier } from '../../core/erreurs/erreur-metier';
import { nomPatient } from '../../shared/nom-patient';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { FormatJourPipe } from '../../core/i18n/format-date.pipe';
import { FacturationPecPanneauComponent } from '../facture-pec/facturation-pec-panneau.component';
import { BureauCnamPipe } from '../../shared/bureau-cnam/bureau-cnam.pipe';
import { AccordDialogComponent, AccordDialogData, AccordDialogResultat } from './accord-dialog.component';
import { PecCompteursComponent } from './pec-compteurs.component';
import { PecStatutsComponent } from './pec-statuts.component';
import { PecStore } from './pec.store';
import { RattacherSerieDialogComponent, RattacherSerieDialogData } from './rattacher-serie-dialog.component';

/**
 * Détail d'une PEC : badge de cycle et pastille d'accord distincts, bureau « 13 (Ben Arous) », compteurs et alerte, signal « sans accord »,
 * actions selon le cycle et la permission (la secrétaire est en lecture seule). Confirmer = validation interne (n'exige pas d'accord reçu,
 * refusée si l'accord est REFUSEE).
 */
@Component({
  selector: 'app-pec-detail',
  providers: [PecStore],
  imports: [BureauCnamPipe, ErreurMetierComponent, FacturationPecPanneauComponent, FormatJourPipe, MatButtonModule, MatProgressBarModule, PecCompteursComponent, PecStatutsComponent, RouterLink, TranslatePipe],
  template: `
    @if (store.chargement()) {
      <mat-progress-bar mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="pec-chargement" />
    }
    @if (store.introuvable()) {
      <p role="alert" data-testid="pec-introuvable">{{ 'error.RESSOURCE_INTROUVABLE' | translate }}</p>
    } @else if (store.erreur(); as cle) {
      <p class="erreur" role="alert" data-testid="pec-chargement-erreur">{{ cle | translate }}</p>
      <button mat-button type="button" (click)="charger()" data-testid="pec-reessayer">{{ 'common.reessayer' | translate }}</button>
    } @else if (store.pec(); as p) {
      <div class="entete">
        <div>
          <h1 data-testid="pec-code" dir="ltr">{{ p.code }}</h1>
          <bdi data-testid="pec-bureau">{{ p.bureauCnam | bureauCnam: p.bureauCnamNom }}</bdi>
        </div>
        <app-pec-statuts [cycle]="p.statutCycle" [accord]="p.statutAccord" />
      </div>
      <p>
        <a [routerLink]="['/patients', p.patient.id]" data-testid="pec-retour">{{ 'pec.retourPatient' | translate }}</a>
        : <span data-testid="pec-patient">{{ nom(p.patient) }}</span>
      </p>

      <div aria-live="polite">
        @if (message(); as m) {
          <p class="bandeau info" role="status" data-testid="pec-message">{{ m | translate }}</p>
        }
        @if (!p.patient.consentementRecueilli) {
          <section class="bandeau alerte" data-testid="pec-bandeau-consentement">
            <span>{{ 'pec.consentementNonRecueilli' | translate }}</span>
            <a mat-button [routerLink]="['/patients', p.patient.id]" data-testid="pec-bandeau-consentement-lien">{{ 'pec.ouvrirFiche' | translate }}</a>
          </section>
        }
        @if (p.avertissements.includes('BUREAU_CNAM_INCONNU')) {
          <p class="bandeau attention" role="status" data-testid="pec-avertissement-bureau">{{ 'avertissement.BUREAU_CNAM_INCONNU' | translate }}</p>
        }
        @if (sansAccord(p) > 0) {
          <p class="bandeau attention" role="status" data-testid="pec-sans-accord">{{ 'pec.sansAccord' | translate: { n: sansAccord(p) } }}</p>
        }
        @if (store.erreurAction(); as e) {
          <app-erreur-metier [erreur]="avecContexte(e.erreur)" testid="pec-erreur" />
          @if (e.champs.length) {
            <section class="bandeau erreur-bandeau" data-testid="pec-champs">
              <span>{{ (e.erreur.code === 'PEC_FIGEE' ? 'pec.figee' : 'pec.incomplete') | translate }}</span>
              <ul>
                @for (c of e.champs; track c) {
                  <li [attr.data-testid]="'pec-champ-' + c">{{ 'pec.champ.' + c | translate }}</li>
                }
              </ul>
            </section>
          }
        }
      </div>

      <section class="carte" [attr.aria-label]="'pec.compteur.faites' | translate">
        <app-pec-compteurs [compteurs]="p.compteurs" />
      </section>

      <section class="carte">
        <dl>
          <dt>{{ 'pec.affiliation' | translate }}</dt>
          <dd data-testid="pec-affiliation" dir="ltr">{{ p.affiliationRacine || '-' }} / {{ p.affiliationCle || '-' }}</dd>
          <dt>{{ 'qualite.libelle' | translate }}</dt>
          <dd data-testid="pec-qualite">{{ p.qualite ? ('qualite.' + p.qualite | translate) : ('qualite.aucune' | translate) }}</dd>
          @if (p.nomAssure) {
            <dt>{{ 'pec.champ.nomAssure' | translate }}</dt><dd data-testid="pec-nom-assure">{{ p.nomAssure }}</dd>
          }
          <dt>{{ 'pec.tarif' | translate }}</dt><dd data-testid="pec-tarif">{{ tarif(p) }}</dd>
          @if (p.frequenceParSemaine) {
            <dt>{{ 'pec.champ.frequenceParSemaine' | translate }}</dt>
            <dd data-testid="pec-frequence">{{ 'pec.frequenceValeur' | translate: { n: p.frequenceParSemaine } }}</dd>
          }
          @if (p.referenceOrdonnance) {
            <dt>{{ 'pec.champ.referenceOrdonnance' | translate }}</dt><dd data-testid="pec-ordonnance">{{ p.referenceOrdonnance }}</dd>
          }
          <dt>{{ 'pec.responsable' | translate }}</dt><dd data-testid="pec-responsable">{{ nomResp(p) }}</dd>
          <dt>{{ 'pec.premiereSeance' | translate }}</dt><dd data-testid="pec-premiere">{{ p.premiereSeance | formatJour }}</dd>
          <dt>{{ 'pec.derniereSeance' | translate }}</dt><dd data-testid="pec-derniere">{{ p.derniereSeance | formatJour }}</dd>
        </dl>
      </section>

      @if (auth.a('MEMOIRE_SEANCES_LIRE')) {
        <div class="actions no-print">
          <a mat-stroked-button [routerLink]="['/pec', p.id, 'memoire']" [attr.aria-label]="'memoire.ouvrirLabel' | translate: { code: p.code }" data-testid="pec-memoire">{{ 'memoire.ouvrir' | translate }}</a>
        </div>
      }
      @if (auth.a('FACTURE_PEC_GERER')) {
        <app-facturation-pec-panneau [pecId]="p.id" [version]="p.version" (factureActive)="factureCnam.set($event)" />
      }

      @if (auth.a('PRISE_EN_CHARGE_ECRIRE') && !verrouillee()) {
        <div class="actions" role="group" [attr.aria-label]="'pec.titre' | translate">
          <button mat-stroked-button type="button" [disabled]="store.occupe()" (click)="ouvrirAccord()"
            [attr.aria-label]="'pec.actionLabel.accord' | translate: { code: p.code }" data-testid="pec-accord-ouvrir">{{ 'pec.action.accord' | translate }}</button>
          @if (p.statutCycle === 'BROUILLON') {
            @if (p.statutAccord === 'REFUSEE') {
              <span data-testid="pec-refusee-info">{{ 'pec.refuseeNonConfirmable' | translate }}</span>
            } @else {
              <button mat-flat-button type="button" [disabled]="store.occupe()" (click)="confirmer()"
                [attr.aria-label]="'pec.actionLabel.confirmer' | translate: { code: p.code }" data-testid="pec-confirmer">{{ 'pec.action.confirmer' | translate }}</button>
            }
          }
          @if (p.statutCycle === 'CONFIRMEE') {
            <!-- U3a.2 (D-C2) : avec une facture CNAM active, « Rouvrir » est désactivé AVANT le clic et la raison est écrite à côté.
                 Il reste focalisable (aria-disabled, pas disabled) : le clic affiche l'explication au lieu d'un aller-retour vers le serveur. -->
            <button mat-stroked-button type="button" [disabled]="store.occupe()" (click)="rouvrir()" [class.bloque]="rouvertureBloquee()"
              [attr.aria-disabled]="rouvertureBloquee() ? 'true' : null" [attr.aria-describedby]="rouvertureBloquee() ? 'pec-rouvrir-raison' : null"
              [attr.aria-label]="'pec.actionLabel.rouvrir' | translate: { code: p.code }" data-testid="pec-rouvrir">{{ 'pec.action.rouvrir' | translate }}</button>
            @if (rouvertureBloquee()) {
              <span id="pec-rouvrir-raison" class="raison" data-testid="pec-rouvrir-raison">{{ 'pec.rouvrirBloquee' | translate }}</span>
            }
          }
          <a mat-stroked-button [routerLink]="['/pec', p.id, 'modifier']" [attr.aria-label]="'pec.actionLabel.modifier' | translate: { code: p.code }" data-testid="pec-modifier">{{ 'pec.action.modifier' | translate }}</a>
          <button mat-stroked-button type="button" [disabled]="store.occupe()" (click)="rattacherSerie()"
            [attr.aria-label]="'pec.actionLabel.rattacherSerie' | translate: { code: p.code }" data-testid="pec-rattacher-serie">{{ 'pec.action.rattacherSerie' | translate }}</button>
        </div>
      } @else if (auth.a('PRISE_EN_CHARGE_LIRE') && !verrouillee()) {
        <!-- U2.5 : jamais de bouton qui mène à un refus ; la secrétaire lit qui doit agir. -->
        <p class="reserve" data-testid="pec-reserve-kine">{{ 'ui.aFaire.KINE' | translate: { action: 'agenda.roleAction.rattacherSerie' | translate } }}</p>
      }
    }
  `,
  styles: `
    :host { display: block; padding: 1rem; max-inline-size: 60rem; }
    .reserve { margin: 0 0 1rem; padding: var(--kine-espace-3); border: 1px dashed var(--kine-neutre-bord); border-radius: var(--kine-rayon); background: var(--kine-neutre-fond); color: var(--kine-neutre-texte); font-weight: 600; }
    .entete { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.75rem; }
    h1 { margin: 0; }
    .carte { border: 1px solid var(--mat-sys-outline-variant); border-radius: 0.5rem; padding: 1rem; margin-block-end: 1rem; }
    dl { display: grid; grid-template-columns: minmax(10rem, max-content) 1fr; gap: 0.4rem 1.5rem; margin: 0; }
    dt { font-weight: 600; }
    dd { margin: 0; overflow-wrap: anywhere; }
    .actions { display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem; margin-block-end: 1rem; }
    .actions button, .actions a { min-block-size: 2.75rem; }
    .bandeau { display: flex; flex-wrap: wrap; align-items: center; gap: 0.75rem; padding: 0.75rem 1rem; margin-block-end: 0.75rem; border-radius: 0.5rem; border-inline-start: 6px solid; }
    .alerte, .erreur-bandeau { background: var(--mat-sys-error-container); color: var(--mat-sys-on-error-container); }
    .attention { background: var(--mat-sys-tertiary-container); color: var(--mat-sys-on-tertiary-container); }
    .info { background: var(--mat-sys-secondary-container); color: var(--mat-sys-on-secondary-container); }
    .erreur { color: var(--mat-sys-error); }
    .bloque { opacity: 0.7; border-style: dashed; }
    .raison { font-size: var(--kine-texte-petit); max-inline-size: 28rem; }
  `,
})
export class PecDetailComponent {
  /** Paramètre de route `:id` (withComponentInputBinding). */
  readonly id = input.required<string>();

  protected readonly store = inject(PecStore);
  protected readonly auth = inject(AuthService);
  private readonly dialog = inject(MatDialog);
  protected readonly nom = nomPatient;
  protected readonly message = signal<string | null>(null);
  /** Facture CNAM active de la dernière lecture du panneau de facturation (kiné seul ; nulle pour la secrétaire, qui ne rouvre pas). */
  protected readonly factureCnam = signal<FactureRef | null>(null);
  protected readonly rouvertureBloquee = computed(() => {
    const f = this.factureCnam();
    return !!f && f.type === 'FACTURE' && f.statut === 'EMISE';
  });
  protected readonly verrouillee = computed(() => pecVerrouillee(this.store.pec()?.statutCycle ?? ''));

  constructor() {
    effect(() => {
      this.id();
      untracked(() => this.charger());
    });
  }

  protected charger(): void {
    this.message.set(null);
    this.store.charger(this.id());
  }

  protected tarif(p: Pec): string {
    return formaterDt(p.tarifCnamMillimes);
  }

  protected nomResp(p: Pec): string {
    return nomPraticien(p.responsable);
  }

  /** Séances faites alors que l'accord est en attente : signal « sans accord » (S4-7), calculé à l'affichage. */
  protected sansAccord(p: Pec): number {
    return p.statutAccord === 'EN_ATTENTE' ? p.compteurs.faites : 0;
  }

  protected ouvrirAccord(): void {
    const pec = this.store.pec();
    if (!pec) return;
    this.dialog
      .open<AccordDialogComponent, AccordDialogData, AccordDialogResultat>(AccordDialogComponent, { width: '32rem', maxWidth: '96vw', data: { pec } })
      .afterClosed()
      .subscribe((r) => {
        if (!r) return;
        this.store.accorder(r.decision, r.nbAutorisees).subscribe(() => this.message.set('pec.message.accordEnregistre'));
      });
  }

  protected confirmer(): void {
    this.message.set(null);
    this.store.confirmer().subscribe(() => this.message.set('pec.message.confirmee'));
  }

  /** Moyens de se débloquer proposés dans le message : recharger CETTE PEC (le bouton garde son data-testid `pec-recharger`). */
  protected avecContexte(e: ErreurMetier): ErreurMetier {
    return { ...e, contexte: { ...e.contexte, recharger: () => this.charger(), lienRecharger: { testid: 'pec-recharger' } } };
  }

  protected rouvrir(): void {
    this.message.set(null);
    if (this.rouvertureBloquee()) {
      // La facture CNAM active est déjà connue : on affiche l'explication (PEC_FACTUREE) sans appeler le serveur.
      this.store.erreurAction.set({ erreur: { code: 'PEC_FACTUREE' }, champs: [] });
      return;
    }
    this.store.rouvrir().subscribe(() => this.message.set('pec.message.rouverte'));
  }

  protected rattacherSerie(): void {
    const pec = this.store.pec();
    if (!pec) return;
    this.dialog
      .open<RattacherSerieDialogComponent, RattacherSerieDialogData, Pec>(RattacherSerieDialogComponent, { width: '42rem', maxWidth: '96vw', data: { pec } })
      .afterClosed()
      .subscribe((p) => {
        if (!p) return;
        this.store.remplacer(p);
        this.message.set('pec.message.serieRattachee');
      });
  }
}
