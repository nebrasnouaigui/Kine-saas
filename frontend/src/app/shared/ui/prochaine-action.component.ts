import { NgTemplateOutlet } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, input, isDevMode } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthService } from '../../core/auth/auth.service';
import { ECRAN_MOBILE } from '../../core/layout/utilisation-mobile';
import { ActionUi } from './action-ui';
import { MinusculePremierePipe } from './minuscule-premiere.pipe';

/**
 * Contrôles de développement : une seule action principale par bloc ; une action désactivée doit dire pourquoi (D-C2).
 * Lève en développement (`dev` vrai), ne fait rien en production.
 */
export function verifierActions(principale: ActionUi | null, secondaires: readonly ActionUi[], dev: boolean): void {
  if (!dev) return;
  const marquees = [...(principale ? [principale] : []), ...secondaires.filter((a) => a.principale)];
  if (marquees.length > 1) {
    throw new Error(`ProchaineAction : une seule action principale par bloc (reçu ${marquees.length} : ${marquees.map((a) => a.id).join(', ')}).`);
  }
  const muette = [...(principale ? [principale] : []), ...secondaires].find((a) => a.desactivee && !a.raisonCle);
  if (muette) throw new Error(`ProchaineAction : l'action « ${muette.id} » est désactivée sans raison (raisonCle obligatoire, pas de bouton grisé muet).`);
}

/**
 * UN bouton principal, les autres actions en secondaire sous « Autres actions » (U1b.2).
 * >= 768 px : le groupe est toujours déplié et dans le DOM (aucun menu à ouvrir, les e2e à 1366 px n'ont rien à changer).
 * Mobile : un `<details>` replié ; les `data-testid` restent dans le DOM.
 * Droit manquant : le texte « À faire par le kiné : ... » remplace le bouton.
 */
@Component({
  selector: 'app-prochaine-action',
  imports: [NgTemplateOutlet, MatButtonModule, TranslatePipe, MinusculePremierePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="pa" data-testid="prochaine-action" [attr.data-compact]="compact() ? 'true' : null" [class.compact]="compact()">
      @if (vue().principale; as p) {
        <ng-container [ngTemplateOutlet]="ligne" [ngTemplateOutletContext]="{ a: p, principal: true }" />
      }
      @if (vue().secondaires.length > 0) {
        @if (mobile()) {
          <details class="autres" data-testid="autres-actions">
            <summary>{{ 'ui.autresActions' | translate }}</summary>
            <div class="rangee">
              @for (a of vue().secondaires; track a.id) {
                <ng-container [ngTemplateOutlet]="ligne" [ngTemplateOutletContext]="{ a: a, principal: false }" />
              }
            </div>
          </details>
        } @else {
          <div class="autres rangee" role="group" [attr.aria-label]="'ui.autresActions' | translate" data-testid="autres-actions">
            @for (a of vue().secondaires; track a.id) {
              <ng-container [ngTemplateOutlet]="ligne" [ngTemplateOutletContext]="{ a: a, principal: false }" />
            }
          </div>
        }
      }
    </div>

    <ng-template #ligne let-a="a" let-principal="principal">
      @if (autorise(a)) {
        <span class="item">
          @if (principal) {
            <button mat-flat-button type="button" class="principal" [attr.data-testid]="a.testid" [disabled]="a.desactivee"
              [attr.aria-label]="a.ariaLabelCle ? (a.ariaLabelCle | translate: a.ariaLabelParametres) : null" [attr.aria-describedby]="a.desactivee ? 'raison-' + a.id : null" (click)="a.declencher()">{{ a.libelleCle | translate }}</button>
          } @else {
            <button mat-stroked-button type="button" class="secondaire" [attr.data-testid]="a.testid" [disabled]="a.desactivee"
              [attr.aria-label]="a.ariaLabelCle ? (a.ariaLabelCle | translate: a.ariaLabelParametres) : null" [attr.aria-describedby]="a.desactivee ? 'raison-' + a.id : null" (click)="a.declencher()">{{ a.libelleCle | translate }}</button>
          }
          @if (a.desactivee) {
            <span class="raison" [id]="'raison-' + a.id">{{ a.raisonCle | translate }}</span>
          }
        </span>
      } @else {
        <p class="reserve" data-testid="action-reservee" [attr.data-action]="a.id">{{ 'ui.aFaire.' + (a.roleQuiPeut ?? 'KINE') | translate: { action: (a.roleLibelleCle ?? a.libelleCle) | translate | minusculePremiere } }}</p>
      }
    </ng-template>
  `,
  styles: `
    :host { display: block; }
    .pa { display: flex; flex-direction: column; gap: var(--kine-espace-2); }
    .principal { inline-size: 100%; min-block-size: var(--kine-cible); }
    .item { display: flex; flex-direction: column; gap: var(--kine-espace-1); }
    .rangee { display: flex; flex-wrap: wrap; gap: var(--kine-espace-2); }
    .secondaire { font-size: var(--kine-texte-petit); }
    /* Vue Semaine sur grand écran : la carte garde une hauteur raisonnable (U2.4). Jamais appliqué sur mobile (cibles tactiles de 48 px). */
    .compact .principal { --mat-button-filled-container-height: 2.25rem; min-block-size: 2.25rem; }
    .compact .secondaire { --mat-button-outlined-container-height: 1.75rem; min-block-size: 1.75rem; padding-inline: var(--kine-espace-2); font-size: 0.75rem; }
    .compact .rangee { gap: var(--kine-espace-1); }
    .compact.pa { gap: var(--kine-espace-1); }
    .raison { font-size: var(--kine-texte-petit); color: var(--kine-neutre-texte); }
    .reserve {
      display: block; margin: 0; padding: var(--kine-espace-3); border: 1px dashed var(--kine-neutre-bord); border-radius: var(--kine-rayon);
      background: var(--kine-neutre-fond); color: var(--kine-neutre-texte); font-size: var(--kine-texte-petit); font-weight: 600;
    }
    details.autres { border-block-start: 1px solid var(--kine-separateur); padding-block-start: var(--kine-espace-1); }
    summary { min-block-size: var(--kine-cible); display: flex; align-items: center; cursor: pointer; font-size: var(--kine-texte-petit); font-weight: 600; color: var(--kine-primaire); }
  `,
})
export class ProchaineActionComponent {
  private readonly auth = inject(AuthService);
  protected readonly mobile = inject(ECRAN_MOBILE);

  readonly principale = input<ActionUi | null>(null);
  readonly secondaires = input<readonly ActionUi[]>([]);
  /** Boutons plus bas pour la vue Semaine d'un grand écran (la carte tient en 200 px) ; le contenu est identique. */
  readonly compact = input(false);

  protected readonly vue = computed(() => {
    const principale = this.principale();
    const secondaires = this.secondaires();
    verifierActions(principale, secondaires, isDevMode());
    // D-128 : la garde de permission vit ICI. Une secondaire sans droit est omise ; une principale sans droit devient « À faire par le kiné : ... » (sauf `texteSansDroit: false`).
    return {
      principale: principale && (this.autorise(principale) || principale.texteSansDroit !== false) ? principale : null,
      secondaires: secondaires.filter((a) => this.autorise(a)),
    };
  });

  protected autorise(a: ActionUi): boolean {
    return !a.permission || this.auth.a(a.permission);
  }
}
