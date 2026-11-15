import { HttpInterceptorFn } from '@angular/common/http';

export const environment: { arabeActif: boolean; intercepteursMock: HttpInterceptorFn[] } = {
  /** Interface arabe exposée : false tant que ar.json n'est pas traduit (revue S1, M-6). */
  arabeActif: false,
  /** Vide en production : le mock n'est jamais importé (cf. environment.mock.ts via fileReplacements). */
  intercepteursMock: [],
};
