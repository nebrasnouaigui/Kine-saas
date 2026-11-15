import { Component, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { ConfigService } from './core/config/config.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, TranslatePipe],
  template: `
    @if (config.donneesFictives()) {
      <div class="bandeau" role="status" data-testid="bandeau-fictif">{{ 'common.donneesFictives' | translate }}</div>
    }
    <router-outlet />
  `,
  styles: `
    .bandeau { background: #b71c1c; color: #fff; text-align: center; padding-block: 0.25rem; font-weight: 600; }
  `,
})
export class App {
  protected readonly config = inject(ConfigService);
}
