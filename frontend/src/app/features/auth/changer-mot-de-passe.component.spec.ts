import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { vi } from 'vitest';
import { AuthService } from '../../core/auth/auth.service';
import { KINE, providersTest } from '../../testing/fixtures';
import { ChangerMotDePasseComponent } from './changer-mot-de-passe.component';

describe('ChangerMotDePasseComponent', () => {
  let fixture: ComponentFixture<ChangerMotDePasseComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  let nav: ReturnType<typeof vi.fn>;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T;

  async function saisir(ancien: string, nouveau: string) {
    for (const [id, v] of [['mdp-ancien', ancien], ['mdp-nouveau', nouveau]] as const) {
      const i = q<HTMLInputElement>(id);
      i.value = v;
      i.dispatchEvent(new Event('input'));
    }
    q<HTMLButtonElement>('mdp-submit').click();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [ChangerMotDePasseComponent], providers: providersTest() }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    nav = vi.fn().mockResolvedValue(true);
    TestBed.inject(Router).navigate = nav as unknown as Router['navigate'];
    TestBed.inject(AuthService).login('a@example.test', 'b').subscribe();
    http.expectOne('/api/v1/auth/login').flush({ ...KINE, doitChangerMotDePasse: true });
    fixture = TestBed.createComponent(ChangerMotDePasseComponent);
    el = fixture.nativeElement;
    await fixture.whenStable();
  });
  afterEach(() => http.verify());

  it('explique que le changement est obligatoire', () => {
    expect(q('mdp-obligatoire')).toBeTruthy();
  });

  it('refuse un mot de passe de moins de 12 caractères (aucun appel)', async () => {
    await saisir('ancien', 'court');
    http.expectNone('/api/v1/auth/mot-de-passe');
    expect(q('mdp-nouveau-erreur').textContent).toContain('validation.MIN_LENGTH');
  });

  it("refuse un mot de passe identique à l'e-mail", async () => {
    await saisir('ancien', 'KINE@example.test');
    http.expectNone('/api/v1/auth/mot-de-passe');
    expect(q('mdp-nouveau-erreur').textContent).toContain('validation.MDP_EGAL_EMAIL');
  });

  it('succès : PUT du contrat puis redirection', async () => {
    await saisir('temporaire-12345', 'nouveau-mot-de-passe-1');
    const r = http.expectOne('/api/v1/auth/mot-de-passe');
    expect(r.request.method).toBe('PUT');
    expect(r.request.body).toEqual({ ancien: 'temporaire-12345', nouveau: 'nouveau-mot-de-passe-1' });
    r.flush(null, { status: 204, statusText: 'No Content' });
    await fixture.whenStable();
    expect(nav).toHaveBeenCalledWith(['/']);
  });

  it('400 avec code de champ MOT_DE_PASSE_INCORRECT : message précis', async () => {
    await saisir('faux-ancien-12345', 'nouveau-mot-de-passe-1');
    http.expectOne('/api/v1/auth/mot-de-passe').flush(
      { status: 400, code: 'VALIDATION_ERROR', errors: [{ field: 'ancien', code: 'MOT_DE_PASSE_INCORRECT' }] },
      { status: 400, statusText: 'B' },
    );
    await fixture.whenStable();
    fixture.detectChanges();
    expect(q('mdp-erreur').textContent).toContain('validation.MOT_DE_PASSE_INCORRECT');
  });

  it('400 : message i18n', async () => {
    await saisir('faux-ancien-12345', 'nouveau-mot-de-passe-1');
    http.expectOne('/api/v1/auth/mot-de-passe').flush({ status: 400, code: 'VALIDATION_ERROR' }, { status: 400, statusText: 'B' });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(q('mdp-erreur').textContent).toContain('error.MDP_REFUSE');
  });
});
