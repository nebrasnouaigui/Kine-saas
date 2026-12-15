import { Component, computed, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { Observable } from 'rxjs';
import { Declaration, FactureIncomplete } from '../../core/api/declaration.models';
import { problemeDe } from '../../core/api/erreur.util';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { aujourdhuiCabinet, jourDe } from '../../core/i18n/dates-cabinet';
import { cleComptage } from '../../core/i18n/pluriel';
import { jourFr } from '../../core/statuts/etapes-declaration';
import { formaterMillimes } from '../../shared/montant/montant';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { DeclarationService } from './declaration.service';

export type GesteDeclaration = 'confirmer' | 'deposer' | 'terminer';
export interface GesteDeclarationDialogData {
  geste: GesteDeclaration;
  declaration: Declaration;
}
/** Résultat : la déclaration à jour (le geste a réussi) ou une suite demandée au parent (recharger la page, ouvrir l'ajout de factures). Fermeture sans valeur = abandon. */
export type ResultatGesteDeclaration = { declaration: Declaration } | { suite: 'recharger' | 'ajouter' };

const RAISONS_CONNUES = ['HORS_CNAM', 'AVOIR', 'ANNULEE', 'ESSAI', 'BUREAU_DIFFERENT', 'PEC_NON_DEPOSABLE'];

/**
 * Dialogue des trois gestes IRRÉVERSIBLES de la déclaration (U3b.7) : Confirmer (code DEC attribué), Déposer (dépôt DÉFINITIF, jour du dépôt), Terminer (clôture manuelle).
 * Libellés d'ACTION sur le bouton (« Confirmer la déclaration », « Déposer définitivement », « Terminer la déclaration »), jamais « OK » ; l'irréversibilité est écrite dans un bloc
 * d'attention. « Déposée » ne dit jamais « acceptée » ; « Terminer » ne dit rien de la réponse de la CNAM et ne touche à aucune PEC (ADR-032).
 * Un refus du serveur reste dans le dialogue (message de déblocage au plus près du bouton) ; DECLARATION_INCOMPLETE liste les factures concernées. Un double clic n'envoie qu'UNE requête.
 */
@Component({
  selector: 'app-geste-declaration-dialog',
  imports: [ErreurMetierComponent, MatButtonModule, MatDialogModule, ReactiveFormsModule, TranslatePipe],
  template: `
    <h2 mat-dialog-title data-testid="geste-titre">{{ cle('titre') | translate }}</h2>
    <form [formGroup]="form" (submit)="$event.preventDefault(); envoyer()" data-testid="geste-form">
      <mat-dialog-content>
        @if (d.codeAffiche) {
          <p class="code" data-testid="geste-code"><bdi dir="ltr">{{ d.codeAffiche }}</bdi></p>
        }
        <p data-testid="geste-explication">{{ cle('explication') | translate: parametres() }}</p>

        @if (data.geste === 'deposer') {
          <label class="champ" for="geste-date">{{ 'declaration.geste.deposer.jour' | translate }}</label>
          <input id="geste-date" class="date" type="date" formControlName="dateDepot" [min]="min ?? ''" [max]="aujourdhui" [attr.aria-describedby]="'geste-date-aide'" data-testid="geste-date" />
          <p class="aide" id="geste-date-aide" data-testid="geste-date-aide">{{ (min ? 'declaration.geste.deposer.jourAide' : 'declaration.geste.deposer.jourAideSansMin') | translate: { min: minFr, max: maxFr } }}</p>
          @if (erreurDate(); as k) {
            <p class="erreur" role="alert" data-testid="geste-date-erreur">{{ k.cle | translate: k.parametres }}</p>
          }
        }

        <p class="bandeau attention" data-nuance="attention" data-testid="geste-irreversible">{{ cle('irreversible') | translate }}</p>

        <div aria-live="polite">
          @if (erreur(); as e) {
            <app-erreur-metier [erreur]="e" testid="geste-erreur" />
          }
          @if (incompletes().length > 0) {
            <p class="liste-titre">{{ 'declaration.geste.incompleteTitre' | translate }}</p>
            <ul class="incompletes">
              @for (i of incompletes(); track i.factureId) {
                <li [attr.data-testid]="'geste-incomplete-' + i.factureId"><bdi dir="ltr">{{ i.repere }}</bdi> {{ i.texteCle | translate: i.parametres }}</li>
              }
            </ul>
          }
        </div>
      </mat-dialog-content>
      <mat-dialog-actions>
        <button mat-button type="button" (click)="ref.close()" data-testid="geste-annuler">{{ 'declaration.geste.annuler' | translate }}</button>
        <button mat-flat-button type="submit" [disabled]="enCours()" data-testid="geste-confirmer">{{ cle('action') | translate }}</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    .code { margin: 0 0 var(--kine-espace-2); font-weight: 700; font-size: 1.25rem; }
    .champ { display: block; margin-block: var(--kine-espace-3) var(--kine-espace-1); font-weight: 600; }
    .date { min-block-size: var(--kine-cible); inline-size: 100%; max-inline-size: 14rem; padding-inline: var(--kine-espace-2); font: inherit; box-sizing: border-box; }
    .aide { margin: var(--kine-espace-1) 0 0; color: var(--kine-texte-secondaire); font-size: var(--kine-texte-petit); }
    .erreur { margin: var(--kine-espace-1) 0 0; color: var(--mat-sys-error); }
    .bandeau { padding: var(--kine-espace-3); border-radius: var(--kine-rayon); border-inline-start: 4px solid; margin-block: var(--kine-espace-3); }
    .attention { background: var(--kine-attention-fond); color: var(--kine-attention-texte); border-color: var(--kine-attention-bord); font-weight: 600; }
    .liste-titre { margin-block: var(--kine-espace-2) var(--kine-espace-1); font-weight: 600; }
    .incompletes { margin: 0; padding-inline-start: var(--kine-espace-4); overflow-wrap: anywhere; }
    mat-dialog-actions { flex-wrap: wrap; gap: var(--kine-espace-2); }
    mat-dialog-actions button { min-block-size: var(--kine-cible); }
  `,
})
export class GesteDeclarationDialogComponent {
  protected readonly data = inject<GesteDeclarationDialogData>(MAT_DIALOG_DATA);
  protected readonly ref = inject<MatDialogRef<GesteDeclarationDialogComponent, ResultatGesteDeclaration>>(MatDialogRef);
  private readonly service = inject(DeclarationService);
  private readonly i18n = inject(TranslateService);
  private readonly cabinet = inject(CabinetStore);

  protected readonly d = this.data.declaration;
  /** Jour du cabinet (yyyy-MM-dd) : valeur par défaut et borne haute du dépôt ; borne basse = jour de la confirmation. Le serveur reste l'autorité (400 OUT_OF_RANGE). */
  protected readonly aujourdhui = aujourdhuiCabinet(this.cabinet.fuseau());
  protected readonly min = this.d.confirmeeLe ? jourDe(this.d.confirmeeLe, this.cabinet.fuseau()) || null : null;
  protected readonly minFr = this.min ? jourFr(this.min) : '';
  protected readonly maxFr = jourFr(this.aujourdhui);

  protected readonly dateDepot = new FormControl(this.aujourdhui, { nonNullable: true, validators: [Validators.required] });
  protected readonly form = new FormGroup({ dateDepot: this.dateDepot });
  protected readonly enCours = signal(false);
  protected readonly erreur = signal<ErreurMetier | null>(null);
  protected readonly erreurDate = signal<{ cle: string; parametres?: Record<string, unknown> } | null>(null);
  protected readonly incompletes = signal<{ factureId: string; repere: string; texteCle: string; parametres: Record<string, unknown> }[]>([]);

  protected readonly parametres = computed(() => {
    const n = this.d.resume.nbFactures;
    return {
      bureau: this.d.bureauCnam, total: `${formaterMillimes(this.d.resume.totalTtcMillimes)} ${this.i18n.instant('devise.dt') as string}`,
      nb: this.i18n.instant(cleComptage('declaration.nbFactures', n), { n }) as string, date: this.d.dateDepot ? jourFr(this.d.dateDepot) : '',
    };
  });

  protected cle(partie: 'titre' | 'explication' | 'irreversible' | 'action'): string {
    return `declaration.geste.${this.data.geste}.${partie}`;
  }

  protected envoyer(): void {
    if (this.enCours()) return;
    this.erreur.set(null);
    this.erreurDate.set(null);
    this.incompletes.set([]);
    const deposer = this.data.geste === 'deposer';
    if (deposer && (!this.dateDepot.value || this.dateDepot.invalid)) {
      this.erreurDate.set({ cle: 'declaration.geste.deposer.jourRequis' });
      return;
    }
    this.enCours.set(true);
    this.appel().subscribe({
      next: (declaration) => this.ref.close({ declaration }),
      error: (e: unknown) => {
        this.enCours.set(false);
        this.traiterRefus(e);
      },
    });
  }

  private appel(): Observable<Declaration> {
    switch (this.data.geste) {
      case 'confirmer':
        return this.service.confirmer(this.d.id);
      case 'deposer':
        return this.service.deposer(this.d.id, this.dateDepot.value);
      case 'terminer':
        return this.service.terminer(this.d.id);
    }
  }

  /** Un 400 sur `dateDepot` va à côté du champ avec les bornes du serveur ; tout autre refus est un message de déblocage, au plus près du bouton. */
  private traiterRefus(e: unknown): void {
    const p = problemeDe(e);
    const champ = p?.code === 'VALIDATION_ERROR' ? p.errors?.find((x) => x.field === 'dateDepot') : undefined;
    if (champ) {
      const min = typeof champ.params?.['min'] === 'string' ? jourFr(champ.params['min']) : null;
      const max = typeof champ.params?.['max'] === 'string' ? jourFr(champ.params['max']) : null;
      this.erreurDate.set(
        champ.code === 'OUT_OF_RANGE' && min && max ? { cle: 'declaration.geste.deposer.jourHorsPlage', parametres: { min, max } } : { cle: 'declaration.geste.deposer.jourInvalide' },
      );
      return;
    }
    const depot = this.data.geste === 'deposer';
    this.erreur.set(
      erreurMetierDe(e, {
        // Au dépôt, une PEC non déposable est SANS ISSUE (retirer une facture n'est plus possible une fois confirmée, D-179) ; le 409 d'état périmé parle de la déclaration.
        raisons: { TRANSITION_INTERDITE: 'DECLARATION', ...(depot ? { DECLARATION_INCOMPLETE: 'DEPOT' } : {}) },
        contexte: { recharger: () => this.ref.close({ suite: 'recharger' }), actionLien: () => this.ref.close({ suite: 'ajouter' }) },
      }),
    );
    if (p?.code === 'DECLARATION_INCOMPLETE' && Array.isArray(p.factures)) this.incompletes.set(p.factures.filter(valide).map((f) => this.ligneIncomplete(f)));
  }

  /** Une ligne par facture : numéro et patient si elle est dans la déclaration affichée, sinon un repère abrégé de son identifiant ; raison en mots (inconnue : texte générique). */
  private ligneIncomplete(f: FactureIncomplete): { factureId: string; repere: string; texteCle: string; parametres: Record<string, unknown> } {
    const l = this.d.lignes.find((x) => x.factureId === f.factureId);
    const raison = this.i18n.instant(`declaration.raisonIncomplete.${RAISONS_CONNUES.includes(f.raison) ? f.raison : 'INCONNUE'}`) as string;
    return l
      ? { factureId: f.factureId, repere: l.numeroAffiche, texteCle: 'declaration.geste.incomplete', parametres: { client: l.clientNom, raison } }
      : { factureId: f.factureId, repere: f.factureId.slice(0, 8), texteCle: 'declaration.geste.incompleteInconnue', parametres: { raison } };
  }
}

const valide = (f: unknown): f is FactureIncomplete => !!f && typeof (f as FactureIncomplete).factureId === 'string' && typeof (f as FactureIncomplete).raison === 'string';
