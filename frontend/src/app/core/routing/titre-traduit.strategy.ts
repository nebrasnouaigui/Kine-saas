import { Injectable, Injector, inject } from '@angular/core';
import { Title } from '@angular/platform-browser';
import { RouterStateSnapshot, TitleStrategy } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { combineLatest, of, take } from 'rxjs';

/**
 * Titre de l'onglet : « <page> · <application> ». Le `title` d'une route est une CLÉ de traduction (`titre.agenda`), jamais un texte en dur
 * ni une donnée personnelle (le titre sert de nom de fichier PDF à l'impression et d'annonce aux lecteurs d'écran). Sans title : le nom de l'application.
 */
@Injectable({ providedIn: 'root' })
export class TitreTraduitStrategy extends TitleStrategy {
  private readonly titre = inject(Title);
  // Résolu à la demande : le Router instancie cette stratégie, et TranslateService dépend (via le chargeur HTTP et les intercepteurs) du Router (NG0200 sinon).
  private readonly injector = inject(Injector);

  override updateTitle(snapshot: RouterStateSnapshot): void {
    const translate = this.injector.get(TranslateService);
    const cle = this.buildTitle(snapshot);
    // `get` attend le chargement des traductions : le premier écran n'affiche jamais une clé brute.
    combineLatest([translate.get('app.nom'), cle ? translate.get(cle) : of(null)])
      .pipe(take(1))
      .subscribe(([nom, page]) => this.titre.setTitle(page ? `${page} · ${nom}` : String(nom)));
  }
}
