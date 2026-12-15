import { HttpErrorResponse, HttpEvent, HttpResponse } from '@angular/common/http';
import { Observable, delay, of, throwError } from 'rxjs';

// Aides communes du mock (importées uniquement par le mock : absentes du build de production).

/** Erreur problem+json (ADR-008) ; `extras` porte les extensions à la racine (ex. champsEnDoublon). */
export const probleme = (status: number, code: string, errors?: unknown[], extras: Record<string, unknown> = {}): Observable<never> =>
  throwError(() => new HttpErrorResponse({ status, error: { status, code, errors, ...extras } }));

export const ok = <T>(body: T, status = 200): Observable<HttpEvent<unknown>> => of(new HttpResponse({ status, body })).pipe(delay(150));
