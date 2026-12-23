import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthService } from '../../core/auth/auth.service';
import { IconeComponent } from '../../shared/ui/icone.component';

/**
 * Page affichée quand la permission d'une route manque (U3a.7, D-83, D-C12) : à la place de la redirection silencieuse vers l'agenda.
 * Confort d'affichage : le serveur reste l'autorité. Le lien mène à l'agenda si l'utilisateur peut le lire, sinon à l'accueil.
 */
@Component({
  selector: 'app-acces-refuse',
  imports: [MatButtonModule, RouterLink, TranslatePipe, IconeComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page" role="alert" data-testid="acces-refuse">
      <app-icone nom="cadenas" grand />
      <h1 data-testid="acces-refuse-titre">{{ 'acces.titre' | translate }}</h1>
      <p data-testid="acces-refuse-texte">{{ 'acces.texte' | translate }}</p>
      @if (auth.a('AGENDA_LIRE')) {
        <a mat-flat-button routerLink="/agenda" data-testid="acces-refuse-lien-agenda">{{ 'acces.agenda' | translate }}</a>
      } @else {
        <a mat-flat-button routerLink="/accueil" data-testid="acces-refuse-lien-accueil">{{ 'acces.accueil' | translate }}</a>
      }
    </section>
  `,
  styles: `
    :host { display: block; padding: var(--kine-espace-4); }
    .page { display: flex; flex-direction: column; align-items: flex-start; gap: var(--kine-espace-3); max-inline-size: 36rem; margin-inline: auto; padding: var(--kine-espace-4); border: 1px solid var(--kine-attention-bord); border-inline-start-width: 4px; border-radius: var(--kine-rayon); background: var(--kine-attention-fond); color: var(--kine-attention-texte); }
    h1 { margin: 0; font-size: var(--kine-titre-page); }
    p { margin: 0; }
    a { min-block-size: var(--kine-cible); }
  `,
})
export class AccesRefuseComponent {
  protected readonly auth = inject(AuthService);
}
