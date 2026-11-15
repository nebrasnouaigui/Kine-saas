import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { providersTest } from './testing/fixtures';
import { App } from './app';
import { ConfigService } from './core/config/config.service';

describe('App (bandeau DONNÉES FICTIVES, y compris hors connexion)', () => {
  const bandeau = (el: HTMLElement) => el.querySelector('[data-testid="bandeau-fictif"]');

  async function monter(donneesFictives: boolean) {
    await TestBed.configureTestingModule({ imports: [App], providers: providersTest() }).compileComponents();
    TestBed.inject(ConfigService).charger().subscribe();
    TestBed.inject(HttpTestingController).expectOne('/api/v1/config').flush({ environnement: 'DEMO', donneesFictives });
    const f = TestBed.createComponent(App);
    await f.whenStable();
    f.detectChanges();
    return f.nativeElement as HTMLElement;
  }

  it('visible quand /config indique donneesFictives=true (sans aucune session)', async () => {
    expect(bandeau(await monter(true))).toBeTruthy();
  });

  it('absent en production', async () => {
    expect(bandeau(await monter(false))).toBeNull();
  });
});
