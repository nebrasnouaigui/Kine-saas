import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatBottomSheet } from '@angular/material/bottom-sheet';
import { MatButtonModule } from '@angular/material/button';
import { MatToolbarModule } from '@angular/material/toolbar';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { filter, map } from 'rxjs';
import { PraticiensService } from '../api/praticiens.service';
import { AuthService } from '../auth/auth.service';
import { CabinetStore } from '../cabinet/cabinet.store';
import { I18nService } from '../i18n/i18n.service';
import { MENU } from './menu';
import { NavigationBasseComponent } from './navigation-basse.component';
import { ECRAN_MOBILE } from './utilisation-mobile';

export { MENU } from './menu';

/**
 * Coquille de l'application connectée. Une seule navigation dans le DOM, quelle que soit la largeur (ADR-030 décision 3) :
 * barre haute d'origine à partir de 768 px, barre basse + feuille « Plus » en dessous.
 */
@Component({
  selector: 'app-shell',
  imports: [MatButtonModule, MatToolbarModule, RouterOutlet, RouterLink, RouterLinkActive, TranslatePipe, NavigationBasseComponent],
  template: `
    @if (mobile()) {
      <header class="barre-fine no-print">
        <a routerLink="/accueil" class="marque" data-testid="menu-accueil">{{ 'app.nom' | translate }}</a>
        @if (i18n.arabeActif) {
          <button mat-button type="button" (click)="i18n.utiliser(autreLangue())" data-testid="langue-bascule"
            [attr.lang]="autreLangue()" [attr.aria-label]="('common.langue.' + autreLangue()) | translate">
            {{ autreLangue().toUpperCase() }}
          </button>
        }
        <span class="moi" data-testid="utilisateur-courant">{{ auth.moi()?.prenom }} {{ auth.moi()?.nom }}</span>
        @if (menu().length === 0) {
          <!-- Sans menu (mot de passe temporaire) la feuille « Plus » n'existe pas : la déconnexion reste accessible ici. -->
          <button mat-button type="button" (click)="deconnecter()" data-testid="deconnexion">{{ 'auth.deconnexion' | translate }}</button>
        }
      </header>
    } @else {
      <mat-toolbar>
        <a routerLink="/accueil" class="marque" data-testid="menu-accueil">{{ 'app.nom' | translate }}</a>
        <nav class="menu" data-testid="menu">
          @for (e of menu(); track e.chemin) {
            <a mat-button [routerLink]="e.chemin" routerLinkActive="actif" [attr.data-testid]="e.testid">{{ e.cle | translate }}</a>
          }
        </nav>
        <span class="espace"></span>
        @if (i18n.arabeActif) {
          <button mat-button type="button" (click)="i18n.utiliser(autreLangue())" data-testid="langue-bascule"
            [attr.lang]="autreLangue()" [attr.aria-label]="('common.langue.' + autreLangue()) | translate">
            {{ autreLangue().toUpperCase() }}
          </button>
        }
        <span class="moi" data-testid="utilisateur-courant">{{ auth.moi()?.prenom }} {{ auth.moi()?.nom }}</span>
        <button mat-button type="button" (click)="deconnecter()" data-testid="deconnexion">{{ 'auth.deconnexion' | translate }}</button>
      </mat-toolbar>
    }
    <main id="contenu" [class.avec-barre]="mobile()"><router-outlet /></main>
    @if (mobile() && menu().length > 0) {
      <app-navigation-basse [entrees]="principales()" [plusCourant]="plusCourant()" [ouvert]="plusOuvert()" (plus)="ouvrirPlus()" />
    }
  `,
  styles: `
    .marque { font-weight: 600; margin-inline-end: 1rem; color: inherit; text-decoration: none; }
    .menu { display: flex; gap: 0.25rem; }
    .espace { flex: 1; }
    .moi { margin-inline: 0.5rem; }
    .actif { font-weight: 700; }
    mat-toolbar { flex-wrap: wrap; block-size: auto; min-block-size: 56px; }
    .barre-fine {
      min-block-size: 2.5rem; display: flex; align-items: center; justify-content: space-between; gap: var(--kine-espace-2);
      padding-inline: var(--kine-espace-4); background: var(--kine-surface); border-block-end: 1px solid var(--kine-separateur);
      font-size: var(--kine-texte-petit); color: var(--kine-texte-secondaire);
    }
    .barre-fine .marque { margin-inline-end: 0; min-block-size: var(--kine-cible); display: inline-flex; align-items: center; color: var(--kine-primaire); }
    .barre-fine .moi { margin-inline: 0; color: var(--kine-texte); font-weight: 600; }
    main.avec-barre { padding-block-end: calc(4rem + env(safe-area-inset-bottom)); }
  `,
})
export class ShellComponent {
  protected readonly auth = inject(AuthService);
  protected readonly i18n = inject(I18nService);
  protected readonly mobile = inject(ECRAN_MOBILE);
  private readonly router = inject(Router);
  private readonly cabinet = inject(CabinetStore);
  private readonly praticiens = inject(PraticiensService);
  private readonly feuille = inject(MatBottomSheet);
  private readonly translate = inject(TranslateService);
  protected readonly autreLangue = computed(() => (this.i18n.langue() === 'fr' ? 'ar' : 'fr'));
  protected readonly plusOuvert = signal(false);
  private readonly url = toSignal(this.router.events.pipe(filter((e) => e instanceof NavigationEnd), map(() => this.router.url)), { initialValue: this.router.url });

  protected readonly menu = computed(() => {
    const moi = this.auth.moi();
    return moi && !moi.doitChangerMotDePasse ? MENU.filter((e) => this.auth.a(e.permission)) : [];
  });
  protected readonly principales = computed(() => this.menu().filter((e) => e.zone === 'principale'));
  private readonly entreesPlus = computed(() => this.menu().filter((e) => e.zone === 'plus'));
  protected readonly plusCourant = computed(() => this.entreesPlus().some((e) => this.url().startsWith(e.chemin)));

  constructor() {
    // E-7 : après la connexion, fuseau et durée par défaut du cabinet, puis praticiens ; tout est vidé à la déconnexion (session purgée comprise).
    effect(() => {
      const moi = this.auth.moi();
      untracked(() => {
        if (moi && !moi.doitChangerMotDePasse && this.auth.a('AGENDA_LIRE')) {
          this.cabinet.charger();
          this.praticiens.charger();
        } else if (!moi) {
          this.cabinet.vider();
          this.praticiens.vider();
        }
      });
    });
  }

  /** La feuille (composant, dialogue) est chargée au premier toucher : elle n'alourdit ni le shell ni le bundle initial. */
  protected ouvrirPlus(): void {
    if (this.plusOuvert()) return;
    this.plusOuvert.set(true);
    void import('./feuille-plus.component').then(({ FeuillePlusComponent }) => {
      const ref = this.feuille.open(FeuillePlusComponent, {
        data: { entrees: this.entreesPlus(), deconnecter: () => this.deconnecter() },
        ariaLabel: this.translate.instant('menu.plus'),
      });
      ref.afterDismissed().subscribe(() => this.plusOuvert.set(false));
    });
  }

  protected deconnecter(): void {
    const fin = () => void this.router.navigate(['/connexion']);
    this.auth.logout().subscribe({ next: fin, error: fin });
  }
}
