import { Pipe, PipeTransform, inject } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';
import { formaterMillimes } from './montant';

/** `{{ 15000 | dt }}` -> « 15,000 DT » (unité traduite : devise.dt). Impur : l'unité suit la langue et le chargement des traductions. */
@Pipe({ name: 'dt', pure: false })
export class DtPipe implements PipeTransform {
  private readonly i18n = inject(TranslateService);

  transform(millimes: number | null | undefined): string {
    if (millimes === null || millimes === undefined || !Number.isFinite(millimes)) return '';
    return `${formaterMillimes(millimes)} ${this.i18n.instant('devise.dt')}`;
  }
}
