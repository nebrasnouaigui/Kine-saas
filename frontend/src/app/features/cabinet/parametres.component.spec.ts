import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { afterEach } from 'vitest';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { PARAMETRES, URL_CABINET, URL_FERIES } from '../../testing/agenda.fixtures';
import { chargerTraductionsFr, providersTest } from '../../testing/fixtures';
import { ParametresComponent } from './parametres.component';

describe('ParametresComponent (S3-12 : durée de séance par défaut)', () => {
  let fixture: ComponentFixture<ParametresComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };
  const saisir = async (valeur: string) => {
    const i = q<HTMLInputElement>('parametres-duree')!;
    i.value = valeur;
    i.dispatchEvent(new Event('input'));
    await maj();
  };

  async function monter(charge = true, traductions = false) {
    await TestBed.configureTestingModule({ imports: [ParametresComponent], providers: providersTest() }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    if (charge) TestBed.inject(CabinetStore).appliquer({ ...PARAMETRES, dureeSeanceDefautMinutes: 45 });
    if (traductions) chargerTraductionsFr();
    fixture = TestBed.createComponent(ParametresComponent);
    el = fixture.nativeElement;
    await maj();
    http.match(URL_FERIES).forEach((r) => r.flush([])); // S3b : la section jours fériés lit sa liste à l'ouverture
    await maj();
  }
  afterEach(() => http.verify());

  it('affiche la durée actuelle, le fuseau en lecture seule et l\'aide « ne modifie pas les séries existantes »', async () => {
    await monter(true, true);
    expect(q<HTMLInputElement>('parametres-duree')!.value).toBe('45');
    expect(q('parametres-fuseau')?.textContent).toBe('Africa/Tunis');
    expect(q('parametres-duree-aide')?.textContent).toContain('Ne modifie pas les séries ni les rendez-vous existants');
    expect(el.textContent).not.toMatch(/\b(parametres|common|validation)\.[A-Za-z]/);
  });

  it('si les paramètres arrivent après l\'ouverture, le champ est alimenté (sans écraser une saisie)', async () => {
    await monter(false);
    http.expectOne(URL_CABINET).flush({ fuseau: 'Africa/Tunis', dureeSeanceDefautMinutes: 20 });
    await maj();
    expect(q<HTMLInputElement>('parametres-duree')!.value).toBe('20');
  });

  it('enregistrer : PATCH {dureeSeanceDefautMinutes} puis message de confirmation', async () => {
    await monter();
    await saisir('20');
    q<HTMLButtonElement>('parametres-enregistrer')!.click();
    const r = http.expectOne(URL_CABINET);
    expect(r.request.method).toBe('PATCH');
    expect(r.request.body).toEqual({ dureeSeanceDefautMinutes: 20 });
    r.flush({ ...PARAMETRES, dureeSeanceDefautMinutes: 20 });
    await maj();
    expect(q('parametres-message')).toBeTruthy();
    expect(TestBed.inject(CabinetStore).dureeSeanceDefautMinutes()).toBe(20);
  });

  it('S3-16 : 4 et 481 refusés avant appel ; 400 OUT_OF_RANGE du serveur affiché sur le champ', async () => {
    await monter();
    for (const d of ['4', '481']) {
      await saisir(d);
      q<HTMLButtonElement>('parametres-enregistrer')!.click();
      await maj();
      expect(q('parametres-duree-erreur'), d).toBeTruthy();
      http.expectNone(URL_CABINET);
    }
    await saisir('100');
    q<HTMLButtonElement>('parametres-enregistrer')!.click();
    http.expectOne(URL_CABINET).flush(
      { status: 400, code: 'VALIDATION_ERROR', errors: [{ field: 'dureeSeanceDefautMinutes', code: 'OUT_OF_RANGE', params: {} }] }, { status: 400, statusText: 'Bad' },
    );
    await maj();
    expect(q('parametres-duree-erreur')?.textContent).toContain('validation.OUT_OF_RANGE');
  });

  it('S3b-1 : la section « Jours fériés du cabinet » est intégrée à l\'écran (aucun nouveau point de menu)', async () => {
    await monter(true, true);
    expect(q('jours-feries')).toBeTruthy();
    expect(q('jours-feries-titre')?.textContent).toContain('Jours fériés du cabinet');
    expect(q('parametres-form')).toBeTruthy();
  });

  it('403 : message error.ACCES_REFUSE', async () => {
    await monter();
    await saisir('20');
    q<HTMLButtonElement>('parametres-enregistrer')!.click();
    http.expectOne(URL_CABINET).flush({ status: 403, code: 'ACCES_REFUSE' }, { status: 403, statusText: 'Forbidden' });
    await maj();
    expect(q('parametres-erreur')?.textContent).toContain('error.ACCES_REFUSE');
  });
});
