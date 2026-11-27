import { Component, ElementRef, Injector, afterNextRender, computed, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialogModule, MatDialogRef, MAT_DIALOG_DATA } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Router, RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { RendezVous } from '../../core/api/agenda.models';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { Encaissement, PaiementEmis } from '../../core/api/encaissement.models';
import { AuthService } from '../../core/auth/auth.service';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { FormatDatePipe } from '../../core/i18n/format-date.pipe';
import { DtPipe } from '../../shared/montant/dt.pipe';
import { NumeroDocumentComponent } from '../../shared/numero-document/numero-document.component';
import { TARIF_MAX_MILLIMES, formaterMillimes, parserDt } from '../../shared/montant/montant';
import { tarifSaisi } from '../../shared/montant/nombre-saisi';
import { appliquerErreursServeur, cleChamp } from '../agenda/erreurs-agenda';
import { EncaissementService } from './encaissement.service';
import { nomPatient } from '../../shared/nom-patient';
import { etapesEncaissement } from '../../core/statuts/etapes-encaissement';
import { EtapesComponent } from '../../shared/ui/etapes.component';
import { StatutBadgeComponent } from '../../shared/ui/statut-badge.component';
import { statutPaiementsAnnules } from './paiements-annules';
import { raisonDocumentNonFacturable } from './raison-document';
import { PaiementFormComponent } from './paiement-form.component';

export interface EncaissementDialogData {
  rdv: RendezVous;
}

/**
 * Encaisser une séance EFFECTUE (S6a-1, S6a-6, S6a-10). Étape 1 : le tarif total (prérempli avec le tarif par défaut du cabinet, obligatoire
 * sans défaut) ; un clic ouvre l'encaissement (POST idempotent). Étape 2 : le résumé calculé par le serveur (tarif, part CNAM seulement si
 * elle est supérieure à 0, reste à charge, avertissements) et le document remis : FACTURE (émission en un clic, mode essai signalé) ou REÇU.
 * T4 : le paiement (montant proposé = solde, mode) se fait dans la même boîte, puis « Imprimer le reçu » ou « Imprimer la facture ».
 * Résultat de fermeture : l'encaissement ouvert (à jour), ou rien.
 */
@Component({
  selector: 'app-encaissement-dialog',
  imports: [DtPipe, ErreurMetierComponent, EtapesComponent, FormatDatePipe, MatButtonModule, MatDialogModule, MatFormFieldModule, MatInputModule, NumeroDocumentComponent, PaiementFormComponent, ReactiveFormsModule, RouterLink, StatutBadgeComponent, TranslatePipe],
  template: `
    <h2 mat-dialog-title data-testid="encaissement-titre">{{ 'encaissement.titre' | translate }}</h2>
    <mat-dialog-content>
      <p class="seance">
        <strong data-testid="encaissement-patient">{{ nomPatient }}</strong>
        <span data-testid="encaissement-seance">{{ data.rdv.debut | formatDate }}</span>
      </p>

      <!-- U3b.6 : « Séance faite », « Payée », « Document remis » ; le statut est un mot (tableau 2.4), jamais la couleur seule. -->
      @let v = vue();
      <span class="statut" data-testid="encaissement-statut" [attr.data-code]="v.statut.code">
        <app-statut-badge [libelleCle]="v.statut.libelleCle" [nuance]="v.statut.nuance" [code]="v.statut.code" [icone]="v.statut.icone" [parametres]="{ montant: (resteDt() | dt) }" />
      </span>
      <app-etapes [etapes]="v.etapes" />

      <div aria-live="polite" data-testid="encaissement-resume-region">
      @if (enc(); as e) {
        <dl class="montants" data-testid="encaissement-resume">
          <div>
            <dt>{{ 'encaissement.tarifTotal' | translate }}</dt>
            <dd class="montant" data-testid="encaissement-tarif-total">{{ e.tarifTotalMillimes | dt }}</dd>
          </div>
          @if (e.partCnamMillimes > 0) {
            <div>
              <dt>{{ 'encaissement.partCnam' | translate }}</dt>
              <dd class="montant" data-testid="encaissement-part-cnam">{{ e.partCnamMillimes | dt }}</dd>
            </div>
          }
          <div class="reste">
            <dt>{{ 'encaissement.reste' | translate }}</dt>
            <dd class="montant" data-testid="encaissement-reste">{{ e.resteAChargeMillimes | dt }}</dd>
          </div>
          @if (e.totalPayeMillimes > 0) {
            <div>
              <dt>{{ 'encaissement.paiement.totalPaye' | translate }}</dt>
              <dd class="montant" data-testid="encaissement-total-paye">{{ e.totalPayeMillimes | dt }}</dd>
            </div>
            <div class="solde">
              <dt>{{ 'encaissement.paiement.solde' | translate }}</dt>
              <dd class="montant" data-testid="encaissement-solde">{{ e.soldeMillimes | dt }}</dd>
            </div>
          }
        </dl>
        @if (message(); as k) {
          <p class="info" role="status" data-testid="encaissement-message-paiement">{{ k | translate }}</p>
        }

        @if (e.avertissements.includes('TARIF_PEC_MANQUANT')) {
          <p class="avertissement" role="status" data-testid="encaissement-avertissement-tarif-pec">{{ 'encaissement.avertissement.TARIF_PEC_MANQUANT' | translate }}</p>
        }
        @if (e.factureCnam; as c) {
          <p class="info" role="status" data-testid="encaissement-facture-cnam">
            {{ 'encaissement.factureCnam' | translate }} <app-numero-document [numero]="c.numeroAffiche" />
            @if (auth.a('FACTURE_PEC_GERER')) {
              <a [routerLink]="['/factures-pec', c.id]" (click)="fermer()" data-testid="encaissement-facture-cnam-lien">{{ 'encaissement.factureCnamLien' | translate }}</a>
            }
          </p>
        }
        @if (e.regularisation.requise) {
          <p class="avertissement" role="status" data-testid="encaissement-regularisation">{{ 'encaissement.regularisation' | translate }}</p>
        }
        @if (e.statut === 'ABANDONNEE') {
          <p class="avertissement" role="status" data-testid="encaissement-abandonne">{{ 'encaissement.abandonne' | translate }}</p>
          <button mat-flat-button type="button" class="rouvrir" [disabled]="enCours()" (click)="rouvrir(e)" data-testid="encaissement-rouvrir">{{ 'encaissement.principal.ROUVRIR' | translate }}</button>
        } @else if (e.resteAChargeMillimes <= 0) {
          <p data-testid="encaissement-rien-a-payer">{{ 'encaissement.etapes.rienAPayerTexte' | translate }}</p>
        } @else if (e.typeDocument === 'FACTURE') {
          <p data-testid="encaissement-document-facture">{{ 'encaissement.document.facture' | translate }}</p>
          @if (!cabinet.facturationReelle()) {
            <p class="essai" data-testid="encaissement-essai">{{ 'encaissement.essai' | translate }}</p>
          }
        } @else {
          <p data-testid="encaissement-document-recu">{{ 'encaissement.document.recu' | translate }}</p>
        }
      }
      </div>
      @if (peutPayer()) {
        <app-paiement-form [encaissement]="enc()!" (paye)="apresPaiement($event)" (recharger)="relire()" />
      }
      @if (!enc()) {
        <mat-form-field subscriptSizing="dynamic" appearance="outline" class="champ">
          <mat-label>{{ 'encaissement.tarif.label' | translate }}</mat-label>
          <input matInput type="text" inputmode="decimal" autocomplete="off" [formControl]="tarif" data-testid="encaissement-tarif" />
          <mat-hint>{{ 'encaissement.tarif.aide' | translate }}</mat-hint>
        </mat-form-field>
        @if (tarif.touched && cle(tarif); as k) {
          <p class="erreur" role="alert" data-testid="encaissement-tarif-erreur">{{ k | translate }}</p>
        }
      }
      <div aria-live="polite">
        @if (erreur(); as e) {
          <app-erreur-metier [erreur]="e" testid="encaissement-erreur" />
        }
      </div>
    </mat-dialog-content>
    <mat-dialog-actions>
      @if (enc(); as e) {
        <button mat-button type="button" (click)="fermer()" data-testid="encaissement-fermer">{{ 'common.fermer' | translate }}</button>
        @if (dernierDocument(); as d) {
          <button mat-flat-button type="button" (click)="imprimer(d)" [attr.data-testid]="d.type === 'recu' ? 'encaissement-imprimer-recu' : 'encaissement-imprimer-facture'">
            {{ (d.type === 'recu' ? 'encaissement.imprimerRecu' : 'encaissement.imprimerFacture') | translate }}
          </button>
        } @else if (e.facture; as f) {
          <button mat-stroked-button type="button" (click)="voirFacture(f.id)" data-testid="encaissement-voir-facture">{{ 'encaissement.voirFacture' | translate: { numero: f.numeroAffiche } }}</button>
        }
        <button mat-stroked-button type="button" (click)="voirDetail(e.id)" data-testid="encaissement-detail">{{ 'encaissement.voirDetail' | translate }}</button>
        @if (peutEmettre()) {
          <button mat-flat-button type="button" [disabled]="enCours()" (click)="emettre(e)" data-testid="encaissement-emettre-facture">{{ 'encaissement.emettreFacture' | translate }}</button>
        }
      } @else {
        <button mat-button type="button" (click)="ref.close()" data-testid="encaissement-annuler">{{ 'common.annuler' | translate }}</button>
        <button mat-flat-button type="button" [disabled]="enCours()" (click)="ouvrir()" data-testid="encaissement-ouvrir">{{ 'encaissement.ouvrir' | translate }}</button>
      }
    </mat-dialog-actions>
  `,
  styles: `
    .seance { display: flex; flex-wrap: wrap; gap: 0.75rem; align-items: baseline; }
    .champ { inline-size: 100%; }
    .montants { display: grid; gap: 0.25rem; margin-block: 0.5rem; }
    .montants div { display: flex; justify-content: space-between; gap: 1rem; }
    .montants dt { opacity: 0.85; }
    .montants dd { margin: 0; }
    .montant { font-variant-numeric: tabular-nums; unicode-bidi: isolate; direction: ltr; }
    .reste, .solde { font-weight: 700; font-size: 1.15rem; }
    .statut { display: inline-flex; margin-block-end: var(--kine-espace-2); }
    .rouvrir { min-block-size: var(--kine-cible); }
    .info { padding: 0.5rem 0.75rem; border-inline-start: 4px solid var(--mat-sys-primary); background: var(--mat-sys-secondary-container); }
    .erreur { color: var(--mat-sys-error); }
    .avertissement, .essai { padding: 0.5rem 0.75rem; border-inline-start: 4px solid var(--mat-sys-tertiary); background: var(--mat-sys-tertiary-container); }
    mat-dialog-actions button { min-block-size: 2.75rem; }
  `,
})
export class EncaissementDialogComponent {
  protected readonly data = inject<EncaissementDialogData>(MAT_DIALOG_DATA);
  protected readonly ref = inject<MatDialogRef<EncaissementDialogComponent, Encaissement>>(MatDialogRef);
  protected readonly cabinet = inject(CabinetStore);
  protected readonly auth = inject(AuthService);
  private readonly service = inject(EncaissementService);
  private readonly router = inject(Router);
  private readonly injector = inject(Injector);
  private readonly hote = inject(ElementRef<HTMLElement>);
  protected readonly cle = cleChamp;

  protected readonly nomPatient = nomPatient(this.data.rdv.patient);
  /** Tarif prérempli avec le défaut du cabinet ; vide et obligatoire sans défaut (S6a-10). Saisie en DT, convertie en millimes entiers. */
  protected readonly tarif = new FormControl(this.tarifInitial(), {
    nonNullable: true, validators: [tarifSaisi(parserDt, TARIF_MAX_MILLIMES, true)],
  });
  /** Groupe minimal pour reporter l'erreur de champ du serveur (tarifTotalMillimes) sur la saisie. */
  private readonly form = new FormGroup({ tarif: this.tarif });
  protected readonly enc = signal<Encaissement | null>(null);
  protected readonly enCours = signal(false);
  protected readonly erreur = signal<ErreurMetier | null>(null);
  protected readonly message = signal<string | null>(null);
  /** Stepper et statut de l'encaissement (U3b.6) : une seule table, `core/statuts`. Avant l'ouverture : « À encaisser ». */
  protected readonly vue = computed(() => {
    const e = this.enc();
    if (!e) return etapesEncaissement({ ouvert: false });
    return etapesEncaissement({
      statut: e.statut, resteAChargeMillimes: e.resteAChargeMillimes, soldeMillimes: e.soldeMillimes, totalPayeMillimes: e.totalPayeMillimes, typeDocument: e.typeDocument,
      dernierPaiementAnnule: statutPaiementsAnnules(e),
    });
  });
  protected readonly resteDt = computed(() => this.enc()?.soldeMillimes ?? 0);
  /** Document remis par le dernier paiement (reçu, ou facture émise au solde nul) : proposé à l'impression. */
  protected readonly dernierDocument = signal<{ type: 'recu' | 'facture'; id: string } | null>(null);
  /** Le formulaire de paiement n'apparaît que pour une créance OUVERTE avec un solde restant. */
  protected readonly peutPayer = computed(() => {
    const e = this.enc();
    return !!e && e.statut === 'OUVERTE' && e.soldeMillimes > 0;
  });
  /** Une facture active (EMISE) interdit une seconde émission ; une facture annulée par avoir permet d'en émettre une nouvelle (nouveau numéro). */
  protected readonly peutEmettre = computed(() => {
    const e = this.enc();
    if (!e || e.typeDocument !== 'FACTURE' || e.statut !== 'OUVERTE' || e.resteAChargeMillimes <= 0) return false;
    return !(e.facture && e.facture.type === 'FACTURE' && e.facture.statut === 'EMISE');
  });

  private tarifInitial(): string {
    const defaut = this.cabinet.tarifSeanceDefautMillimes();
    return defaut === null ? '' : formaterMillimes(defaut);
  }

  protected ouvrir(): void {
    if (this.enCours()) return;
    this.tarif.markAsTouched();
    if (this.tarif.invalid) return;
    this.enCours.set(true);
    this.erreur.set(null);
    this.service.ouvrir(this.data.rdv.id, parserDt(this.tarif.value.trim())).subscribe({
      next: (e) => {
        this.enCours.set(false);
        this.enc.set(e);
        this.focaliserEtape2();
      },
      error: (err: unknown) => {
        this.enCours.set(false);
        if (appliquerErreursServeur(err, this.form, { tarifTotalMillimes: 'tarif' })) return;
        this.erreur.set(erreurMetierDe(err));
      },
    });
  }

  /** La bascule étape 1 -> 2 détruit le champ focalisé : le focus va à l'action principale (montant du paiement), puis émettre la facture, sinon Fermer. */
  private focaliserEtape2(): void {
    afterNextRender(() => {
      const racine = this.hote.nativeElement as HTMLElement;
      const cible = racine.querySelector<HTMLElement>('[data-testid="paiement-montant"]')
        ?? racine.querySelector<HTMLElement>('[data-testid="encaissement-emettre-facture"]')
        ?? racine.querySelector<HTMLElement>('[data-testid="encaissement-fermer"]');
      cible?.focus();
    }, { injector: this.injector });
  }

  /** « Rouvrir » un encaissement abandonné (U3b.6) : même appel idempotent que l'ouverture, avec le tarif de l'instantané ; un refus s'affiche en message de déblocage. */
  protected rouvrir(e: Encaissement): void {
    if (this.enCours()) return;
    this.enCours.set(true);
    this.erreur.set(null);
    this.service.ouvrir(e.rendezVousId, e.tarifTotalMillimes).subscribe({
      next: (rouvert) => {
        this.enCours.set(false);
        this.enc.set(rouvert);
        this.focaliserEtape2();
      },
      error: (err: unknown) => {
        this.enCours.set(false);
        this.erreur.set(erreurMetierDe(err));
      },
    });
  }

  protected emettre(e: Encaissement): void {
    if (this.enCours()) return;
    this.enCours.set(true);
    this.erreur.set(null);
    this.service.emettreFacture(e.id).subscribe({
      next: (f) => {
        this.enCours.set(false);
        this.voirFacture(f.id);
      },
      error: (err: unknown) => {
        this.enCours.set(false);
        // U3a.4 / U3a.5 : le serveur ne dit pas pourquoi la facture est impossible ; l'encaissement chargé le dit (reste à charge nul ou reçu).
        const raison = raisonDocumentNonFacturable(e);
        this.erreur.set(erreurMetierDe(err, raison ? { raisons: { DOCUMENT_NON_FACTURABLE: raison } } : {}));
      },
    });
  }

  /** Après un paiement : l'encaissement du serveur remplace celui de l'écran ; le reçu OU la facture émise est proposé à l'impression. */
  protected apresPaiement(r: PaiementEmis): void {
    this.enc.set(r.encaissement);
    this.dernierDocument.set(r.recu ? { type: 'recu', id: r.recu.id } : r.facture ? { type: 'facture', id: r.facture.id } : null);
    this.message.set(r.encaissement.soldeMillimes > 0 ? 'encaissement.paiement.partiel' : 'encaissement.paiement.solde0');
    this.focaliserApresPaiement();
  }

  /** VERSION_CONFLICT : l'écran est périmé, on relit l'encaissement (aucune donnée n'est conservée localement). */
  protected relire(): void {
    const e = this.enc();
    if (!e) return;
    this.service.lire(e.id).subscribe({ next: (x) => this.enc.set(x), error: () => undefined });
  }

  /** Le focus reste dans la boîte : sur l'impression du document remis, sinon sur le montant restant à payer ou sur Fermer. */
  private focaliserApresPaiement(): void {
    afterNextRender(() => {
      const racine = this.hote.nativeElement as HTMLElement;
      const cible = racine.querySelector<HTMLElement>('[data-testid="encaissement-imprimer-recu"]')
        ?? racine.querySelector<HTMLElement>('[data-testid="encaissement-imprimer-facture"]')
        ?? racine.querySelector<HTMLElement>('[data-testid="paiement-montant"]')
        ?? racine.querySelector<HTMLElement>('[data-testid="encaissement-fermer"]');
      cible?.focus();
    }, { injector: this.injector });
  }

  protected imprimer(d: { type: 'recu' | 'facture'; id: string }): void {
    void this.router.navigate([d.type === 'recu' ? '/recus' : '/factures', d.id]);
    this.ref.close(this.enc() ?? undefined);
  }

  protected voirDetail(id: string): void {
    void this.router.navigate(['/encaissements', id]);
    this.ref.close(this.enc() ?? undefined);
  }

  protected voirFacture(id: string): void {
    void this.router.navigate(['/factures', id]);
    this.ref.close(this.enc() ?? undefined);
  }

  protected fermer(): void {
    this.ref.close(this.enc() ?? undefined);
  }
}
