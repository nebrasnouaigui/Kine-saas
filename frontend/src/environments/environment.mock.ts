import { HttpInterceptorFn } from '@angular/common/http';
import { mockBackendInterceptor } from '../app/core/api/mock-backend.interceptor';

/** Configuration « mock » uniquement (fileReplacements d'angular.json). */
export const environment: { arabeActif: boolean; intercepteursMock: HttpInterceptorFn[] } = {
  arabeActif: false,
  intercepteursMock: [mockBackendInterceptor],
};
