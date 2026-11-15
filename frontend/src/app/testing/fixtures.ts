import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { EnvironmentProviders, Provider } from '@angular/core';
import { provideRouter, Routes } from '@angular/router';
import { provideTranslateService } from '@ngx-translate/core';
import { Moi } from '../core/api/models';
import { csrfInterceptor } from '../core/auth/csrf.interceptor';
import { erreurInterceptor } from '../core/auth/erreur.interceptor';

export const KINE: Moi = {
  id: '10000000-0000-4000-8000-000000000001',
  email: 'kine@example.test',
  nom: 'Demo',
  prenom: 'Kine',
  role: 'KINE',
  cabinetId: '00000000-0000-4000-8000-000000000001',
  cabinetNom: 'Cabinet fictif',
  permissions: ['UTILISATEUR_GERER', 'AUDIT_LIRE', 'PATIENT_LIRE'],
  doitChangerMotDePasse: false,
};
export const SECRETAIRE: Moi = {
  ...KINE,
  id: '10000000-0000-4000-8000-000000000002',
  email: 'secretaire@example.test',
  role: 'SECRETAIRE',
  permissions: ['PATIENT_LIRE'],
};

/** Providers communs : HTTP de test (avec nos intercepteurs si demandé), router, i18n sans chargeur (les clés s'affichent). */
export function providersTest(routes: Routes = [], avecIntercepteurs = false): (Provider | EnvironmentProviders)[] {
  return [
    provideHttpClient(withInterceptors(avecIntercepteurs ? [csrfInterceptor, erreurInterceptor] : [])),
    provideHttpClientTesting(),
    provideRouter(routes),
    provideTranslateService({ lang: 'fr', fallbackLang: 'fr' }),
  ];
}
