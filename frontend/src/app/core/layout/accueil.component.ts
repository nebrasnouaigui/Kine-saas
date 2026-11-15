import { Component, inject } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthService } from '../auth/auth.service';

@Component({
  selector: 'app-accueil',
  imports: [TranslatePipe],
  template: `
    <section style="padding: 1rem">
      <h1 data-testid="accueil-titre">{{ 'accueil.bienvenue' | translate: { nom: auth.moi()?.prenom ?? auth.moi()?.nom } }}</h1>
      <p>{{ auth.moi()?.cabinetNom }}</p>
    </section>
  `,
})
export class AccueilComponent {
  protected readonly auth = inject(AuthService);
}
