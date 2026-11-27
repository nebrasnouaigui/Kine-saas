import { Component, effect, inject, input, output, untracked } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthService } from '../../core/auth/auth.service';
import { PecResume } from '../../core/api/pec.models';
import { BureauCnamPipe } from '../../shared/bureau-cnam/bureau-cnam.pipe';
import { AideContextuelleComponent } from '../../shared/ui/aide-contextuelle.component';
import { EtatVideListeComponent } from '../../shared/ui/etat-vide-liste.component';
import { PecCompteursComponent } from './pec-compteurs.component';
import { PecStatutsComponent } from './pec-statuts.component';
import { PecStore } from './pec.store';

/**
 * Prises en charge d'un patient, dans sa fiche (S4). Un patient SANS PEC (hors CNAM) n'a ni compteur ni alerte ni erreur : seule l'action
 * « Créer une PEC » reste disponible (S4-16). Chaque PEC montre ses deux statuts distincts (cycle et accord), ses compteurs et l'alerte
 * « N séances restantes » décidée par le serveur. Lecture seule pour la secrétaire (pas de création).
 */
@Component({
  selector: 'app-pec-liste',
  providers: [PecStore],
  imports: [AideContextuelleComponent, BureauCnamPipe, EtatVideListeComponent, MatButtonModule, MatProgressBarModule, PecCompteursComponent, PecStatutsComponent, RouterLink, TranslatePipe],
  template: `
    <section class="carte" data-testid="pec-liste" [attr.aria-label]="'pec.titre' | translate">
      <div class="entete">
        <h2>{{ 'pec.titre' | translate }}</h2>
        <!-- Aide contextuelle au premier usage : « PEC » = prise en charge CNAM (glossaire). -->
        <app-aide-contextuelle terme="pec" />
        @if (auth.a('PRISE_EN_CHARGE_ECRIRE')) {
          <a mat-stroked-button [routerLink]="['/patients', patientId(), 'pec', 'nouveau']" [attr.aria-label]="'pec.creerLabel' | translate: { patient: patientNom() }" data-testid="pec-creer">
            {{ 'pec.creer' | translate }}
          </a>
        }
      </div>
      @if (store.chargement()) {
        <mat-progress-bar mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="pec-liste-chargement" />
      }
      @if (store.erreur(); as cle) {
        <p class="erreur" role="alert" data-testid="pec-liste-erreur">
          {{ cle | translate }}
          <button mat-button type="button" (click)="store.chargerListe(patientId())" data-testid="pec-liste-reessayer">{{ 'common.reessayer' | translate }}</button>
        </p>
      } @else if (store.listeChargee() && store.liste().length === 0) {
        <!-- Dans la fiche, l'action principale est celle de la fiche (« Créer la prise en charge » ou « À faire par le kiné ») : un seul bouton principal par écran (U2). -->
        <app-etat-vide-liste code="PEC_PATIENT" sansAction />
      }
      @for (p of store.liste(); track p.id) {
        <article class="pec" [attr.data-testid]="'pec-ligne-' + p.id">
          <header>
            <span class="code" dir="ltr" [attr.data-testid]="'pec-code-' + p.id">{{ p.code }}</span>
            <bdi class="bureau" [attr.data-testid]="'pec-bureau-' + p.id">{{ p.bureauCnam | bureauCnam: p.bureauCnamNom }}</bdi>
            <app-pec-statuts [cycle]="p.statutCycle" [accord]="p.statutAccord" [autorisees]="p.compteurs.autorisees" [prescrites]="p.compteurs.prescrites" />
            <a mat-stroked-button [routerLink]="['/pec', p.id]" [attr.aria-label]="'pec.ouvrirLabel' | translate: { code: p.code }" [attr.data-testid]="'pec-ouvrir-' + p.id">
              {{ 'pec.ouvrir' | translate }}
            </a>
          </header>
          <app-pec-compteurs [compteurs]="p.compteurs" />
        </article>
      }
    </section>
  `,
  styles: `
    :host { display: block; }
    .carte { border: 1px solid var(--mat-sys-outline-variant); border-radius: 0.5rem; padding: 0 1rem 1rem; margin-block-end: 1rem; }
    .entete { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.75rem; }
    .pec { padding-block: 0.75rem; border-block-start: 1px solid var(--mat-sys-outline-variant); }
    .pec header { display: flex; flex-wrap: wrap; align-items: center; gap: 0.75rem; margin-block-end: 0.5rem; }
    .code { font-weight: 700; font-size: 1.1rem; }
    .bureau { opacity: 0.85; }
    .pec header a { margin-inline-start: auto; min-block-size: 2.75rem; }
    .erreur { color: var(--mat-sys-error); }
  `,
})
export class PecListeComponent {
  readonly patientId = input.required<string>();
  /** Nom du patient, pour les aria-labels contextuels. */
  readonly patientNom = input('');

  protected readonly store = inject(PecStore);
  protected readonly auth = inject(AuthService);
  /** La liste chargée, remontée à la fiche patient (qui en tire sa prochaine action). */
  readonly liste = output<PecResume[]>();

  constructor() {
    effect(() => {
      if (this.store.listeChargee()) this.liste.emit(this.store.liste());
    });
    effect(() => {
      const id = this.patientId();
      untracked(() => this.store.chargerListe(id));
    });
  }

}
