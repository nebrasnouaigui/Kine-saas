import { Component, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { ConfigService } from './core/config/config.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, TranslatePipe],
  template: `
    @if (config.donneesFictives()) {
      <div class="bandeau attention" role="status" data-testid="bandeau-fictif">{{ 'common.donneesFictives' | translate }}</div>
    }
    <router-outlet />
  `,
  styles: `
    .bandeau {
      block-size: 28px; display: flex; align-items: center; justify-content: center;
      background: var(--kine-attention-fond); color: var(--kine-attention-texte); border-block-end: 1px solid var(--kine-attention-bord);
      font-size: 0.75rem; font-weight: 700; letter-spacing: 0.02em;
    }
  `,
})
export class App {
  protected readonly config = inject(ConfigService);
}
