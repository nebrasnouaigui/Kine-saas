import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MatDialog, MatDialogRef } from '@angular/material/dialog';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { Utilisateur } from '../../core/api/models';
import { providersTest } from '../../testing/fixtures';
import { UtilisateurCreationDialogComponent } from './utilisateur-creation-dialog.component';
import { UtilisateursListeComponent } from './utilisateurs-liste.component';

const SEC: Utilisateur = {
  id: '20000000-0000-4000-8000-000000000001', email: 'sec@example.test', nom: 'Sec', prenom: 'Fictive', role: 'SECRETAIRE',
  actif: true, verrouilleJusqua: null, derniereConnexion: null,
};
const KIN: Utilisateur = { ...SEC, id: '20000000-0000-4000-8000-000000000002', email: 'kine@example.test', role: 'KINE' };

describe('UtilisateursListeComponent', () => {
  let fixture: ComponentFixture<UtilisateursListeComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = (id: string) => el.querySelector(`[data-testid="${id}"]`) as HTMLElement | null;

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [UtilisateursListeComponent], providers: providersTest() }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(UtilisateursListeComponent);
    el = fixture.nativeElement;
    await fixture.whenStable();
  });
  afterEach(() => http.verify());

  async function charger(l: Utilisateur[]) {
    http.expectOne('/api/v1/utilisateurs').flush(l);
    await fixture.whenStable();
    fixture.detectChanges();
  }

  it('liste les utilisateurs du cabinet', async () => {
    await charger([KIN, SEC]);
    expect(q('utilisateur-sec@example.test')).toBeTruthy();
    expect(q('utilisateur-kine@example.test')).toBeTruthy();
    expect(q('utilisateur-sec@example.test')?.textContent).toContain('role.SECRETAIRE');
  });

  it("propose de désactiver une secrétaire mais pas le kiné, et PATCH selon le contrat", async () => {
    await charger([KIN, SEC]);
    expect(q('toggle-kine@example.test')).toBeNull();
    q('toggle-sec@example.test')!.click();
    const r = http.expectOne(`/api/v1/utilisateurs/${SEC.id}`);
    expect(r.request.method).toBe('PATCH');
    expect(r.request.body).toEqual({ actif: false });
    r.flush({ ...SEC, actif: false });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(q('statut-sec@example.test')?.textContent).toContain('utilisateurs.inactif');
  });

  it('propose de déverrouiller un compte verrouillé', async () => {
    const futur = new Date(Date.now() + 600000).toISOString();
    await charger([{ ...SEC, verrouilleJusqua: futur }]);
    q('deverrouiller-sec@example.test')!.click();
    const r = http.expectOne(`/api/v1/utilisateurs/${SEC.id}`);
    expect(r.request.body).toEqual({ deverrouiller: true });
    r.flush({ ...SEC });
  });

  it('403 : affiche une erreur i18n', async () => {
    http.expectOne('/api/v1/utilisateurs').flush({ status: 403, code: 'FORBIDDEN' }, { status: 403, statusText: 'F' });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(q('utilisateurs-erreur')?.textContent).toContain('error.UNKNOWN');
  });

  it('ouvre le dialogue de création et ajoute la ligne créée', async () => {
    await charger([KIN]);
    const dialog = TestBed.inject(MatDialog);
    const open = vi.spyOn(dialog, 'open').mockReturnValue({ afterClosed: () => of(SEC) } as unknown as MatDialogRef<unknown>);
    q('utilisateur-creer')!.click();
    await fixture.whenStable();
    fixture.detectChanges();
    expect(open).toHaveBeenCalled();
    expect(q('utilisateur-sec@example.test')).toBeTruthy();
  });
});

describe('UtilisateurCreationDialogComponent', () => {
  let fixture: ComponentFixture<UtilisateurCreationDialogComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const close = vi.fn();
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T;

  async function saisir(v: { nom: string; email: string; mdp: string }) {
    for (const [id, val] of [['creation-nom', v.nom], ['creation-email', v.email], ['creation-mdp', v.mdp]] as const) {
      const i = q<HTMLInputElement>(id);
      i.value = val;
      i.dispatchEvent(new Event('input'));
    }
    q<HTMLButtonElement>('creation-submit').click();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  beforeEach(async () => {
    close.mockClear();
    await TestBed.configureTestingModule({
      imports: [UtilisateurCreationDialogComponent],
      providers: [...providersTest(), { provide: MatDialogRef, useValue: { close } }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(UtilisateurCreationDialogComponent);
    el = fixture.nativeElement;
    await fixture.whenStable();
  });
  afterEach(() => http.verify());

  it('crée une SECRETAIRE avec mot de passe temporaire et ferme avec le résultat', async () => {
    await saisir({ nom: 'Sec', email: 'sec@example.test', mdp: 'temporaire-12345' });
    const r = http.expectOne('/api/v1/utilisateurs');
    expect(r.request.method).toBe('POST');
    expect(r.request.body).toEqual({ email: 'sec@example.test', nom: 'Sec', role: 'SECRETAIRE', motDePasseTemporaire: 'temporaire-12345' });
    r.flush(SEC, { status: 201, statusText: 'Created' });
    expect(close).toHaveBeenCalledWith(SEC);
  });

  it('refuse un mot de passe temporaire trop court sans appel API', async () => {
    await saisir({ nom: 'Sec', email: 'sec@example.test', mdp: 'court' });
    http.expectNone('/api/v1/utilisateurs');
    expect(el.textContent).toContain('validation.MIN_LENGTH');
  });

  it('409 EMAIL_DEJA_UTILISE : message sur le champ e-mail', async () => {
    await saisir({ nom: 'Sec', email: 'sec@example.test', mdp: 'temporaire-12345' });
    http.expectOne('/api/v1/utilisateurs').flush({ status: 409, code: 'EMAIL_DEJA_UTILISE' }, { status: 409, statusText: 'C' });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(q('creation-email-pris')).toBeTruthy();
    expect(close).not.toHaveBeenCalled();
  });
});
