import { ChangeDetectionStrategy, Component, ElementRef, afterNextRender, computed, inject, input, isDevMode } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthService } from '../../core/auth/auth.service';
import { ContexteDeblocage, cleDeblocage, resoudreAvecRepli } from '../../core/erreurs/catalogue-deblocage';
import { IconeComponent } from './icone.component';
import { MinusculePremierePipe } from './minuscule-premiere.pipe';

type Variante = 'peut' | 'autre' | 'sans-issue';

/**
 * Message de déblocage (U1b.5) : ce qui se passe, comment se débloquer, qui peut le faire.
 * - rôle qui peut : le moyen est un lien ou un bouton ;
 * - autre rôle : « Demandez au kiné : ... », jamais de bouton ;
 * - `PERSONNE` : variante « sans issue », elle dit la vérité sans inventer de chemin.
 * `role="alert"`, focus à l'apparition, aucune disparition automatique. Le code technique n'est visible que dans « Détails pour le support ».
 */
@Component({
  selector: 'app-message-deblocage',
  imports: [RouterLink, MatButtonModule, TranslatePipe, IconeComponent, MinusculePremierePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="deblocage" role="alert" tabindex="-1" [attr.data-testid]="testid() ?? 'message-deblocage'" [attr.data-code]="code()" [attr.data-raison]="raison() ?? null" [attr.data-variante]="vue().variante">
      <app-icone [nom]="vue().variante === 'sans-issue' ? 'cadenas' : 'erreur'" grand />
      <div class="corps">
        <p class="quoi" data-testid="deblocage-quoi">{{ vue().cle.quoi | translate }}</p>
        @switch (vue().variante) {
          @case ('peut') {
            <p data-testid="deblocage-comment">{{ vue().cle.comment | translate }}</p>
            @if (vue().lien; as l) {
              @if (l.chemin) {
                <a mat-flat-button class="action" [routerLink]="l.chemin" data-testid="deblocage-action" [attr.data-action]="l.testid">{{ l.libelleCle | translate }}</a>
              } @else {
                <button mat-flat-button type="button" class="action" (click)="l.declencher?.()" [attr.data-testid]="l.testidBouton ?? 'deblocage-action'" [attr.data-action]="l.testid">{{ l.libelleCle | translate }}</button>
              }
            }
            <p class="qui" data-testid="deblocage-qui">{{ 'ui.deblocage.vousPouvez' | translate }}</p>
          }
          @case ('autre') {
            <p data-testid="deblocage-comment">{{ 'ui.deblocage.demandez.' + vue().roleQuiPeut | translate: { action: (vue().cle.comment | translate | minusculePremiere) } }}</p>
            <p class="qui" data-testid="deblocage-qui">{{ vue().cle.qui | translate }}</p>
          }
          @default {
            <p data-testid="deblocage-comment">{{ vue().cle.comment | translate }}</p>
          }
        }
        <details class="support" data-testid="deblocage-details">
          <summary>{{ 'ui.deblocage.details' | translate }}</summary>
          <p>{{ 'ui.deblocage.code' | translate: { code: codeSupport() ?? vue().codeComplet } }}</p>
        </details>
      </div>
    </div>
  `,
  styles: `
    :host { display: block; }
    .deblocage {
      display: flex; gap: var(--kine-espace-2); align-items: flex-start; padding: var(--kine-espace-3);
      border: 1px solid var(--kine-erreur-bord); border-inline-start-width: 4px; border-radius: var(--kine-rayon);
      background: var(--kine-erreur-fond); color: var(--kine-erreur-texte);
    }
    .deblocage[data-variante='sans-issue'] { background: var(--kine-neutre-fond); color: var(--kine-neutre-texte); border-color: var(--kine-neutre-bord); }
    .deblocage[data-variante='autre'] { background: var(--kine-attention-fond); color: var(--kine-attention-texte); border-color: var(--kine-attention-bord); }
    .corps { display: flex; flex-direction: column; gap: var(--kine-espace-2); min-inline-size: 0; }
    p { margin: 0; overflow-wrap: anywhere; }
    .quoi { font-weight: 700; }
    .qui { font-size: var(--kine-texte-petit); font-weight: 600; }
    .action { align-self: flex-start; min-block-size: var(--kine-cible); }
    .support { font-size: var(--kine-texte-petit); }
    summary { min-block-size: var(--kine-cible); display: flex; align-items: center; cursor: pointer; }
  `,
})
export class MessageDeblocageComponent {
  private readonly auth = inject(AuthService);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);

  /** Code technique de l'erreur (ex. `SEANCE_FACTUREE`). */
  readonly code = input.required<string>();
  /** Raison fournie par le serveur quand elle change le message (ex. `PAIEMENT_ACTIF`). */
  readonly raison = input<string | undefined>(undefined);
  readonly contexte = input<ContexteDeblocage>({});
  /** Code brut du serveur quand il n'est pas au catalogue : montré SEULEMENT dans « Détails pour le support » (jamais dans le texte principal). */
  readonly codeSupport = input<string | undefined>(undefined);
  /** Rôle courant ; par défaut celui de la session. Sert aussi à montrer les deux points de vue dans le catalogue. */
  readonly role = input<'KINE' | 'SECRETAIRE' | null>(null);
  /** `data-testid` du conteneur d'erreur de l'écran (conservé tel quel) ; par défaut `message-deblocage`. */
  readonly testid = input<string | undefined>(undefined);
  /** Donne le focus au bloc à l'apparition (faux dans le catalogue pour ne pas voler le focus). */
  readonly focus = input(true);

  protected readonly vue = computed(() => {
    // Hors développement, un code inconnu se résout sur le message générique (D-116) ; en développement il lève une erreur.
    const { cle, entree } = resoudreAvecRepli(this.code(), this.raison(), isDevMode());
    const roleCourant = this.role() ?? this.auth.moi()?.role ?? null;
    const variante: Variante =
      entree.roleQuiPeut === 'PERSONNE' ? 'sans-issue' : entree.roleQuiPeut === 'TOUS' || entree.roleQuiPeut === roleCourant ? 'peut' : 'autre';
    return {
      cle: { quoi: cleDeblocage(cle, 'quoi'), comment: cleDeblocage(cle, 'comment'), qui: cleDeblocage(cle, 'qui') },
      codeComplet: cle,
      variante,
      roleQuiPeut: entree.roleQuiPeut,
      lien: variante === 'peut' ? (entree.lien?.(this.contexte()) ?? null) : null,
    };
  });

  constructor() {
    afterNextRender(() => {
      if (!this.focus()) return;
      const bloc = this.hote.nativeElement.querySelector<HTMLElement>('.deblocage');
      bloc?.focus({ preventScroll: true });
      // Visible sans défilement manuel (D-C11). Absent de jsdom.
      if (typeof bloc?.scrollIntoView === 'function') bloc.scrollIntoView({ block: 'nearest' });
    });
  }
}
