import { Injectable, inject } from '@angular/core';
import { MatPaginatorIntl } from '@angular/material/paginator';
import { TranslateService } from '@ngx-translate/core';

/** Libellés du mat-paginator traduits (clés pagination.*), mis à jour au changement de langue. */
@Injectable()
export class PaginatorIntlI18n extends MatPaginatorIntl {
  private readonly translate = inject(TranslateService);

  constructor() {
    super();
    this.maj();
    this.translate.onLangChange.subscribe(() => this.maj());
    this.translate.onTranslationChange.subscribe(() => this.maj());
  }

  override getRangeLabel = (page: number, taille: number, total: number): string => {
    if (total === 0 || taille === 0) return this.translate.instant('pagination.plage0', { total: 0 });
    const debut = page * taille + 1;
    const fin = Math.min((page + 1) * taille, total);
    return this.translate.instant('pagination.plage', { debut, fin, total });
  };

  private maj(): void {
    const t = (k: string): string => this.translate.instant(`pagination.${k}`);
    this.itemsPerPageLabel = t('parPage');
    this.nextPageLabel = t('suivante');
    this.previousPageLabel = t('precedente');
    this.firstPageLabel = t('premiere');
    this.lastPageLabel = t('derniere');
    this.changes.next();
  }
}
