import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { EnvironmentProviders, Provider } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Routes } from '@angular/router';
import { HttpTestingController } from '@angular/common/http/testing';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { provideTranslateService, TranslateService } from '@ngx-translate/core';
import { Moi } from '../core/api/models';
import { AuthService } from '../core/auth/auth.service';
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
  permissions: ['UTILISATEUR_GERER', 'AUDIT_LIRE', 'PATIENT_LIRE', 'PATIENT_ECRIRE', 'CONSENTEMENT_ECRIRE', 'AGENDA_LIRE', 'AGENDA_ECRIRE', 'CABINET_PARAMETRER', 'PRISE_EN_CHARGE_LIRE', 'PRISE_EN_CHARGE_ECRIRE', 'ENCAISSER', 'ENCAISSEMENT_ANNULER', 'FACTURE_PEC_GERER', 'MEMOIRE_SEANCES_LIRE', 'DECLARATION_GERER'],
  doitChangerMotDePasse: false,
};
export const SECRETAIRE: Moi = {
  ...KINE,
  id: '10000000-0000-4000-8000-000000000002',
  email: 'secretaire@example.test',
  role: 'SECRETAIRE',
  permissions: ['PATIENT_LIRE', 'PATIENT_ECRIRE', 'CONSENTEMENT_ECRIRE', 'AGENDA_LIRE', 'AGENDA_ECRIRE', 'PRISE_EN_CHARGE_LIRE', 'ENCAISSER'],
};
/** Utilisateur en lecture seule des patients (ni écriture, ni consentement). */
export const LECTEUR: Moi = { ...SECRETAIRE, id: '10000000-0000-4000-8000-000000000003', permissions: ['PATIENT_LIRE'] };

/** Providers communs : HTTP de test (avec nos intercepteurs si demandé), router, i18n sans chargeur (les clés s'affichent). */
export function providersTest(routes: Routes = [], avecIntercepteurs = false): (Provider | EnvironmentProviders)[] {
  return [
    provideHttpClient(withInterceptors(avecIntercepteurs ? [csrfInterceptor, erreurInterceptor] : [])),
    provideHttpClientTesting(),
    provideRouter(routes),
    provideTranslateService({ lang: 'fr', fallbackLang: 'fr' }),
  ];
}

/** Ouvre une session de test (les permissions de l'utilisateur pilotent les boutons des écrans). */
export function connecterEn(moi: Moi): void {
  TestBed.inject(AuthService).login('test@example.test', 'x').subscribe();
  TestBed.inject(HttpTestingController).expectOne('/api/v1/auth/login').flush(moi);
}

/** Charge les vraies traductions françaises (public/i18n/fr.json) : détecte un `| translate` oublié dans un gabarit. */
export function chargerTraductionsFr(): void {
  const fr = JSON.parse(readFileSync(resolve(process.cwd(), 'public/i18n/fr.json'), 'utf8')) as Parameters<TranslateService['setTranslation']>[1];
  TestBed.inject(TranslateService).setTranslation('fr', fr);
}
