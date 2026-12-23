import { HttpInterceptorFn } from '@angular/common/http';

const METHODES_SURES = new Set(['GET', 'HEAD', 'OPTIONS']);
const COOKIE = 'XSRF-TOKEN';
const ENTETE = 'X-XSRF-TOKEN';

export function lireCookie(nom: string, source: string = document.cookie): string | null {
  for (const part of source.split(';')) {
    const [k, ...v] = part.trim().split('=');
    if (k === nom) return decodeURIComponent(v.join('='));
  }
  return null;
}

/** ADR-004 : jeton CSRF du cookie renvoyé en en-tête sur les méthodes non sûres, même origine uniquement. */
export const csrfInterceptor: HttpInterceptorFn = (req, next) => {
  if (METHODES_SURES.has(req.method) || /^https?:\/\//i.test(req.url)) return next(req);
  const jeton = lireCookie(COOKIE);
  return next(jeton ? req.clone({ setHeaders: { [ENTETE]: jeton } }) : req);
};
