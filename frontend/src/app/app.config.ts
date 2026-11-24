import { provideHttpClient, withInterceptors, withNoXsrfProtection } from '@angular/common/http';
import { ApplicationConfig, inject, provideAppInitializer, provideBrowserGlobalErrorListeners } from '@angular/core';
import { TitleStrategy, provideRouter, withComponentInputBinding, withInMemoryScrolling, withPreloading } from '@angular/router';
import { provideTranslateService } from '@ngx-translate/core';
import { provideTranslateHttpLoader } from '@ngx-translate/http-loader';
import { environment } from '../environments/environment';
import { AuthService } from './core/auth/auth.service';
import { ConfigService } from './core/config/config.service';
import { demarrer } from './core/config/demarrage';
import { csrfInterceptor } from './core/auth/csrf.interceptor';
import { erreurInterceptor } from './core/auth/erreur.interceptor';
import { I18nService } from './core/i18n/i18n.service';
import { PrechargementParPermission } from './core/routing/precharge-par-permission';
import { TitreTraduitStrategy } from './core/routing/titre-traduit.strategy';
import { routes } from './app.routes';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(
      routes,
      withComponentInputBinding(),
      withInMemoryScrolling({ scrollPositionRestoration: 'top' }), // retour en haut de page à chaque navigation
      withPreloading(PrechargementParPermission), // après connexion, en idle, seulement les routes que les permissions autorisent
    ),
    { provide: TitleStrategy, useClass: TitreTraduitStrategy }, // titre d'onglet traduit par route
    provideHttpClient(
      withNoXsrfProtection(), // remplacé par notre csrfInterceptor (testé)
      withInterceptors([csrfInterceptor, erreurInterceptor, ...environment.intercepteursMock]),
    ),
    provideTranslateService({
      lang: 'fr',
      fallbackLang: 'fr',
      loader: provideTranslateHttpLoader({ prefix: '/i18n/', suffix: '.json' }),
    }),
    provideAppInitializer(() => {
      inject(I18nService).init();
      return demarrer(inject(ConfigService), inject(AuthService));
    }),
  ],
};
