import { Component, DestroyRef, ElementRef, Injector, afterNextRender, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Router, RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { Encaissement, Paiement, PaiementEmis } from '../../core/api/encaissement.models';
import { etapesEncaissement } from '../../core/statuts/etapes-encaissement';
import { ActionUi } from '../../shared/ui/action-ui';
import { EtapesComponent } from '../../shared/ui/etapes.component';
import { ProchaineActionComponent } from '../../shared/ui/prochaine-action.component';
import { StatutBadgeComponent } from '../../shared/ui/statut-badge.component';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { AuthService } from '../../core/auth/auth.service';
import { FormatDatePipe, FormatJourPipe } from '../../core/i18n/format-date.pipe';
import { DtPipe } from '../../shared/montant/dt.pipe';
import { NumeroDocumentComponent } from '../../shared/numero-document/numero-document.component';
import { AnnulerPaiementDialogComponent, AnnulerPaiementDialogData } from './annuler-paiement-dialog.component';
import { CorrigerDialogComponent, CorrigerDialogData } from './corriger-dialog.component';
import { EncaissementService, RechargementDemande, estRechargement } from './encaissement.service';
import { PaiementFormComponent } from './paiement-form.component';
import { estPaiementAnnule, statutPaiementsAnnules } from './paiements-annules';

const MOTIFS_REGULARISATION: readonly string[] = ['PEC_AJOUTEE', 'PEC_RETIREE', 'PEC_CHANGEE', 'HORS_ACCORD_MODIFIE'];

/**
 * Détail d'un encaissement (route /encaissements/:id, permission ENCAISSER) : résumé, paiements (annulations en négatif), paiement du solde,
 * documents, SIGNAL de régularisation (la part CNAM figée n'est jamais recalculée seule) et action « corriger » (ENCAISSEMENT_ANNULER, seulement
 * sans paiement actif ni facture active). L'annulation d'un paiement (ENCAISSEMENT_ANNULER) demande une confirmation. Le serveur reste l'autorité.
 */
@Component({
  selector: 'app-encaissement-detail',
  imports: [DtPipe, ErreurMetierComponent, EtapesComponent, FormatDatePipe, FormatJourPipe, MatButtonModule, MatProgressBarModule, NumeroDocumentComponent, PaiementFormComponent, ProchaineActionComponent, RouterLink, StatutBadgeComponent, TranslatePipe],
  template: `
    <div class="entete">
      <h1 data-testid="detail-enc-titre">{{ 'encaissement.detail.titre' | translate }}</h1>
      <a mat-stroked-button routerLink="/impayes" data-testid="detail-enc-retour">{{ 'encaissement.detail.retour' | translate }}</a>
    </div>

    @if (chargement()) {
      <mat-progress-bar mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="detail-enc-chargement" />
    }
    <div aria-live="polite">
      @if (erreur(); as e) {
        <app-erreur-metier [erreur]="e" testid="detail-enc-erreur" />
        <button mat-button type="button" (click)="charger()" data-testid="detail-enc-reessayer">{{ 'common.reessayer' | translate }}</button>
      }
    </div>

    @if (enc(); as e) {
      <section class="carte resume" tabindex="-1" aria-live="polite" data-testid="detail-enc-resume" [attr.aria-label]="'encaissement.titre' | translate">
        <p class="seance">
          <strong data-testid="detail-enc-patient">{{ e.patient.prenom }} {{ e.patient.nom }}</strong>
          <span data-testid="detail-enc-seance">{{ e.debutSeance | formatDate }}</span>
          <span class="statut" data-testid="detail-enc-statut" [attr.data-code]="vue().statut.code">
            <app-statut-badge [libelleCle]="vue().statut.libelleCle" [nuance]="vue().statut.nuance" [code]="vue().statut.code" [icone]="vue().statut.icone" [parametres]="{ montant: (e.soldeMillimes | dt) }" />
          </span>
        </p>
        <!-- U3b.6 : 3 étapes et UN principal (« Encaisser », « Encaisser le reste », « Remettre la facture », « Imprimer le reçu », « Rouvrir »). Reste à charge 0 : aucun bouton de paiement. -->
        <app-etapes [etapes]="vue().etapes" />
        @if (vue().texteCle; as t) {
          <p class="aide" data-testid="detail-enc-rien-a-payer">{{ t | translate }}</p>
        }
        <app-prochaine-action class="principal" [principale]="principale()" />
        <dl class="montants">
          <div>
            <dt>{{ 'encaissement.tarifTotal' | translate }}</dt>
            <dd class="montant" data-testid="detail-enc-tarif">{{ e.tarifTotalMillimes | dt }}</dd>
          </div>
          @if (e.partCnamMillimes > 0) {
            <div>
              <dt>{{ 'encaissement.partCnam' | translate }}</dt>
              <dd class="montant" data-testid="detail-enc-part-cnam">{{ e.partCnamMillimes | dt }}</dd>
            </div>
          }
          <div>
            <dt>{{ 'encaissement.reste' | translate }}</dt>
            <dd class="montant" data-testid="detail-enc-reste">{{ e.resteAChargeMillimes | dt }}</dd>
          </div>
          <div>
            <dt>{{ 'encaissement.detail.dejaPaye' | translate }}</dt>
            <dd class="montant" data-testid="detail-enc-paye">{{ e.totalPayeMillimes | dt }}</dd>
          </div>
          <div class="solde">
            <dt>{{ 'encaissement.paiement.solde' | translate }}</dt>
            <dd class="montant" data-testid="detail-enc-solde">{{ e.soldeMillimes | dt }}</dd>
          </div>
        </dl>
        @if (alerte(); as a) {
          <app-erreur-metier [erreur]="a" testid="detail-enc-alerte" [focus]="false" />
        }
        @if (message(); as k) {
          <p class="info" role="status" data-testid="detail-enc-message">{{ k | translate }}</p>
        }
        @if (e.avertissements.includes('TARIF_PEC_MANQUANT')) {
          <p class="avertissement" role="status" data-testid="detail-enc-avertissement-tarif-pec">{{ 'encaissement.avertissement.TARIF_PEC_MANQUANT' | translate }}</p>
        }
        @if (e.factureCnam; as c) {
          <p class="info" role="status" data-testid="detail-enc-facture-cnam">
            {{ 'encaissement.factureCnam' | translate }} <app-numero-document [numero]="c.numeroAffiche" />
            @if (auth.a('FACTURE_PEC_GERER')) {
              <a [routerLink]="['/factures-pec', c.id]" data-testid="detail-enc-facture-cnam-lien">{{ 'encaissement.factureCnamLien' | translate }}</a>
            }
          </p>
        }
        @if (e.regularisation.requise) {
          <div class="avertissement" role="status" data-testid="detail-enc-regularisation">
            <strong>{{ 'encaissement.regularisationSignal' | translate }}</strong>
            @if (cleMotif(e); as m) {
              <span data-testid="detail-enc-regularisation-motif">{{ m | translate }}</span>
            }
            <span>{{ 'encaissement.regularisation' | translate }}</span>
          </div>
        }
        <div class="actions">
          @if (e.facture; as f) {
            <button mat-stroked-button type="button" (click)="ouvrir(['/factures', f.id])" data-testid="detail-enc-facture">
              {{ 'encaissement.voirFacture' | translate: { numero: f.numeroAffiche } }}
            </button>
          }
          @if (peutCorriger()) {
            <button mat-stroked-button type="button" (click)="corriger(e)" data-testid="detail-enc-corriger">{{ 'encaissement.detail.corriger' | translate }}</button>
          } @else if (e.regularisation.requise && auth.a('ENCAISSEMENT_ANNULER')) {
            <p class="aide" data-testid="detail-enc-correction-bloquee">{{ 'encaissement.detail.correctionBloquee' | translate }}</p>
          }
        </div>
      </section>

      <section class="carte" [attr.aria-label]="'encaissement.detail.paiements' | translate">
        <h2>{{ 'encaissement.detail.paiements' | translate }}</h2>
        @if (e.paiements.length === 0) {
          <p data-testid="detail-enc-aucun-paiement">{{ 'encaissement.detail.aucunPaiement' | translate }}</p>
        }
        <ul class="paiements">
          @for (p of e.paiements; track p.id) {
            <li [attr.data-testid]="'paiement-ligne-' + p.id" [class.inverse]="p.type === 'ANNULATION'">
              <span class="type">{{ 'encaissement.detail.type.' + p.type | translate }}</span>
              <span>{{ p.datePaiement | formatJour }}</span>
              <span>{{ 'mode.' + p.mode | translate }}</span>
              <span class="montant">{{ (p.type === 'ANNULATION' ? -p.montantMillimes : p.montantMillimes) | dt }}</span>
              @if (estAnnule(e, p)) {
                <span class="etiquette" [attr.data-testid]="'paiement-annule-' + p.id">{{ 'encaissement.detail.annule' | translate }}</span>
              }
              @if (p.recuId; as r) {
                <button mat-button type="button" (click)="ouvrir(['/recus', r])" [attr.data-testid]="'paiement-recu-' + p.id">{{ 'encaissement.detail.voirRecu' | translate }}</button>
              }
              @if (p.type === 'PAIEMENT' && !estAnnule(e, p) && auth.a('ENCAISSEMENT_ANNULER')) {
                <button mat-stroked-button type="button" (click)="annuler(p)" [attr.aria-label]="'encaissement.detail.annulerPaiementLabel' | translate: { montant: (p.montantMillimes | dt) }"
                  [attr.data-testid]="'paiement-annuler-' + p.id">{{ 'encaissement.detail.annulerPaiement' | translate }}</button>
              }
            </li>
          }
        </ul>
      </section>

      @if (peutPayer()) {
        <section class="carte">
          <app-paiement-form [encaissement]="e" (paye)="apresPaiement($event)" (recharger)="charger()" />
        </section>
      }
    }
  `,
  styles: `
    :host { display: block; padding: 1rem; max-inline-size: 50rem; }
    .entete { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.75rem; }
    .carte { border: 1px solid var(--mat-sys-outline-variant); border-radius: 0.5rem; padding: 0.5rem 1rem 1rem; margin-block-end: 1rem; }
    .resume:focus { outline: 2px solid var(--mat-sys-primary); }
    .seance { display: flex; flex-wrap: wrap; gap: 0.75rem; align-items: baseline; }
    .etiquette { padding: 0.1rem 0.6rem; border-radius: 1rem; background: var(--kine-neutre-fond); color: var(--kine-neutre-texte); }
    .principal { margin-block: var(--kine-espace-3); }
    .montants { display: grid; gap: 0.25rem; margin-block: 0.5rem; }
    .montants div { display: flex; justify-content: space-between; gap: 1rem; }
    .montants dt { opacity: 0.85; }
    .montants dd { margin: 0; }
    .solde { font-weight: 700; font-size: 1.15rem; }
    .montant { font-variant-numeric: tabular-nums; unicode-bidi: isolate; direction: ltr; }
    .paiements { list-style: none; margin: 0; padding: 0; display: grid; gap: 0.5rem; }
    .paiements li { display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem 1rem; padding-block: 0.25rem; border-block-end: 1px solid var(--mat-sys-outline-variant); }
    .paiements .inverse { color: var(--mat-sys-error); }
    .paiements .type { font-weight: 600; }
    .actions { display: flex; flex-wrap: wrap; gap: 0.5rem; align-items: center; margin-block-start: 0.75rem; }
    .actions button, .paiements button { min-block-size: 2.75rem; }
    .info { padding: 0.5rem 0.75rem; border-inline-start: 4px solid var(--mat-sys-primary); background: var(--mat-sys-secondary-container); }
    .avertissement { display: flex; flex-wrap: wrap; gap: 0.5rem; padding: 0.5rem 0.75rem; border-inline-start: 4px solid var(--mat-sys-tertiary); background: var(--mat-sys-tertiary-container); }
    .aide { opacity: 0.85; margin: 0; }
    .erreur { color: var(--mat-sys-error); }
  `,
})
export class EncaissementDetailComponent {
  /** Paramètre de route (`/encaissements/:id`), lié par withComponentInputBinding. */
  readonly id = input.required<string>();

  protected readonly auth = inject(AuthService);
  private readonly service = inject(EncaissementService);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  private readonly injector = inject(Injector);
  private readonly hote = inject(ElementRef<HTMLElement>);

  protected readonly enc = signal<Encaissement | null>(null);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<ErreurMetier | null>(null);
  protected readonly message = signal<string | null>(null);
  /** Erreur d'une action refusée car l'écran était périmé : affichée APRÈS relecture du détail. */
  protected readonly alerte = signal<ErreurMetier | null>(null);
  protected readonly dernierDocument = signal<{ type: 'recu' | 'facture'; id: string } | null>(null);

  /** Stepper et statut (U3b.6) : une seule table, `core/statuts`. */
  protected readonly vue = computed(() => {
    const e = this.enc();
    if (!e) return etapesEncaissement({ ouvert: false });
    return etapesEncaissement({
      statut: e.statut, resteAChargeMillimes: e.resteAChargeMillimes, soldeMillimes: e.soldeMillimes, totalPayeMillimes: e.totalPayeMillimes, typeDocument: e.typeDocument,
      dernierPaiementAnnule: statutPaiementsAnnules(e),
    });
  });

  /**
   * L'UNIQUE bouton principal (U3b.6). Les `data-testid` d'impression existants sont conservés : le reçu ou la facture à remettre vient du dernier paiement (reçu non annulé)
   * ou de la facture de l'encaissement.
   */
  protected readonly principale = computed<ActionUi | null>(() => {
    const e = this.enc();
    if (!e) return null;
    const action = this.vue().action;
    const permission = 'ENCAISSER';
    const cle = (a: string) => `encaissement.principal.${a}`;
    const d = this.dernierDocument();
    switch (action) {
      case 'ENCAISSER':
      case 'ENCAISSER_RESTE':
        return this.peutPayer() ? { id: 'encaisser', libelleCle: cle(action), testid: 'detail-enc-encaisser', permission, declencher: () => this.versPaiement() } : null;
      case 'REMETTRE_FACTURE': {
        const id = d?.type === 'facture' ? d.id : e.facture && e.facture.type === 'FACTURE' && e.facture.statut === 'EMISE' ? e.facture.id : null;
        return id ? { id: 'remettre-facture', libelleCle: cle(action), testid: 'detail-imprimer-facture', permission, declencher: () => this.ouvrir(['/factures', id]) } : null;
      }
      case 'IMPRIMER_RECU': {
        const id = d?.type === 'recu' ? d.id : this.dernierRecu(e);
        return id ? { id: 'imprimer-recu', libelleCle: cle(action), testid: 'detail-imprimer-recu', permission, declencher: () => this.ouvrir(['/recus', id]) } : null;
      }
      case 'ROUVRIR':
        return { id: 'rouvrir', libelleCle: cle(action), testid: 'detail-enc-rouvrir', permission, declencher: () => this.rouvrir(e) };
      default:
        return null;
    }
  });

  protected readonly peutPayer = computed(() => {
    const e = this.enc();
    return !!e && e.statut === 'OUVERTE' && e.soldeMillimes > 0;
  });
  /** Corriger : ENCAISSEMENT_ANNULER, créance OUVERTE, aucun paiement non annulé, aucune facture active (sinon le serveur répond 409). */
  protected readonly peutCorriger = computed(() => {
    const e = this.enc();
    if (!e || e.statut !== 'OUVERTE' || !this.auth.a('ENCAISSEMENT_ANNULER')) return false;
    if (e.paiements.some((p) => p.type === 'PAIEMENT' && !this.estAnnule(e, p))) return false;
    return !(e.facture && e.facture.type === 'FACTURE' && e.facture.statut === 'EMISE');
  });

  constructor() {
    effect(() => {
      this.id();
      untracked(() => this.charger());
    });
    inject(DestroyRef).onDestroy(() => this.dialog.closeAll());
  }

  protected charger(alerte: ErreurMetier | null = null): void {
    this.alerte.set(null);
    this.chargement.set(true);
    this.erreur.set(null);
    this.service.lire(this.id()).subscribe({
      next: (e) => {
        this.chargement.set(false);
        this.enc.set(e);
        if (alerte) this.annoncerAlerte(alerte);
      },
      error: (err: unknown) => {
        this.chargement.set(false);
        this.enc.set(null);
        this.erreur.set(erreurMetierDe(err));
      },
    });
  }

  /** Un paiement est annulé quand une écriture ANNULATION le vise. */
  protected estAnnule(e: Encaissement, p: Paiement): boolean {
    return estPaiementAnnule(e, p);
  }

  /** Reçu du dernier paiement NON annulé (le reçu d'un paiement annulé n'est jamais proposé). */
  private dernierRecu(e: Encaissement): string | null {
    const actifs = e.paiements.filter((p) => p.type === 'PAIEMENT' && !estPaiementAnnule(e, p) && !!p.recuId);
    const dernier = [...actifs].sort((a, b) => a.createdAt.localeCompare(b.createdAt)).pop();
    return dernier?.recuId ?? null;
  }

  /** « Encaisser » : amène sur le montant à payer (le formulaire est dans la page). */
  private versPaiement(): void {
    const champ = (this.hote.nativeElement as HTMLElement).querySelector<HTMLElement>('[data-testid="paiement-montant"]');
    champ?.scrollIntoView?.({ block: 'center' });
    champ?.focus();
  }

  /** « Rouvrir » un encaissement abandonné : même appel idempotent que l'ouverture, avec le tarif de l'instantané. */
  protected rouvrir(e: Encaissement): void {
    this.alerte.set(null);
    this.service.ouvrir(e.rendezVousId, e.tarifTotalMillimes).subscribe({
      next: (rouvert) => {
        this.enc.set(rouvert);
        this.erreur.set(null);
        this.annoncer('encaissement.message.rouvert');
      },
      error: (err: unknown) => this.erreur.set(erreurMetierDe(err)),
    });
  }

  protected cleMotif(e: Encaissement): string | null {
    const m = e.regularisation.motif;
    return m && MOTIFS_REGULARISATION.includes(m) ? `encaissement.regularisationMotif.${m}` : null;
  }

  protected apresPaiement(r: PaiementEmis): void {
    this.enc.set(r.encaissement);
    this.dernierDocument.set(r.recu ? { type: 'recu', id: r.recu.id } : r.facture ? { type: 'facture', id: r.facture.id } : null);
    this.annoncer(r.encaissement.soldeMillimes > 0 ? 'encaissement.paiement.partiel' : 'encaissement.paiement.solde0');
  }

  protected annuler(p: Paiement): void {
    this.dialog
      .open<AnnulerPaiementDialogComponent, AnnulerPaiementDialogData, PaiementEmis | RechargementDemande>(AnnulerPaiementDialogComponent, { width: '36rem', maxWidth: '96vw', data: { paiement: p } })
      .afterClosed()
      .subscribe((r) => {
        if (!r) return;
        if (estRechargement(r)) {
          this.charger({ ...r.erreur, contexte: { ...r.erreur.contexte, recharger: () => this.charger() } });
          return;
        }
        this.enc.set(r.encaissement);
        this.dernierDocument.set(null);
        this.annoncer('annulation.fait');
      });
  }

  protected corriger(e: Encaissement): void {
    this.dialog
      .open<CorrigerDialogComponent, CorrigerDialogData, Encaissement | RechargementDemande>(CorrigerDialogComponent, { width: '36rem', maxWidth: '96vw', data: { encaissement: e } })
      .afterClosed()
      .subscribe((corrige) => {
        if (!corrige) return;
        if (estRechargement(corrige)) {
          this.charger({ ...corrige.erreur, contexte: { ...corrige.erreur.contexte, recharger: () => this.charger() } });
          return;
        }
        this.enc.set(corrige);
        this.annoncer('correction.fait');
      });
  }

  protected imprimer(d: { type: 'recu' | 'facture'; id: string }): void {
    this.ouvrir([d.type === 'recu' ? '/recus' : '/factures', d.id]);
  }

  protected ouvrir(commande: string[]): void {
    void this.router.navigate(commande);
  }

  private annoncerAlerte(erreur: ErreurMetier): void {
    this.alerte.set(erreur);
    afterNextRender(() => {
      (this.hote.nativeElement as HTMLElement).querySelector<HTMLElement>('[data-testid="detail-enc-resume"]')?.focus();
    }, { injector: this.injector });
  }

  /** Message dans la région aria-live du résumé, puis focus sur ce résumé (le contenu qui vient de changer est annoncé et atteint au clavier). */
  private annoncer(cle: string): void {
    this.message.set(cle);
    afterNextRender(() => {
      (this.hote.nativeElement as HTMLElement).querySelector<HTMLElement>('[data-testid="detail-enc-resume"]')?.focus();
    }, { injector: this.injector });
  }
}
