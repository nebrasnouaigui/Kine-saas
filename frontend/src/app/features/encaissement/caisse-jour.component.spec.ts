import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { afterEach } from 'vitest';
import { Caisse } from '../../core/api/encaissement.models';
import { formaterMillimes } from '../../shared/montant/montant';
import { aujourdhuiCabinet } from '../../core/i18n/dates-cabinet';
import { ID_PAIEMENT, ID_PAIEMENT_ANNUL, annulation, caisse, paiement } from '../../testing/encaissement.fixtures';
import { KINE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { CaisseJourComponent } from './caisse-jour.component';

const URL_CAISSE = '/api/v1/caisse';

describe('CaisseJourComponent (S6a-4, S6a-7 : caisse du jour, totaux par mode et général, annulations en négatif)', () => {
  let fixture: ComponentFixture<CaisseJourComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };
  const aujourdhui = aujourdhuiCabinet('Africa/Tunis');
  const requete = () => http.expectOne((r) => r.url === URL_CAISSE);
  const choisirDate = async (v: string) => {
    const i = q<HTMLInputElement>('caisse-date')!;
    i.value = v;
    i.dispatchEvent(new Event('change'));
    await maj();
  };

  async function monter(c: Caisse | null = caisse()) {
    await TestBed.configureTestingModule({ imports: [CaisseJourComponent], providers: providersTest() }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    chargerTraductionsFr();
    connecterEn(KINE); // la route /caisse exige ENCAISSER : l'état vide propose alors son bouton
    fixture = TestBed.createComponent(CaisseJourComponent);
    el = fixture.nativeElement;
    await fixture.whenStable();
    if (c) {
      requete().flush(c);
      await maj();
    }
  }
  afterEach(() => http.verify());

  it('au chargement : la caisse d\'AUJOURD\'HUI (jour du cabinet) est demandée, le sélecteur affiche ce jour', async () => {
    await monter(null);
    const r = requete();
    expect(r.request.params.get('date')).toBe(aujourdhui);
    r.flush(caisse({ date: aujourdhui }));
    await maj();
    expect(q<HTMLInputElement>('caisse-date')!.value).toBe(aujourdhui);
  });

  it('totaux par mode (espèces, chèque, virement) et total général en DT, libellés réels, aucune clé brute', async () => {
    await monter(caisse({ totauxParMode: { ESPECES: 41500, CHEQUE: 11500, VIREMENT: 11500 }, totalGeneralMillimes: 64500 }));
    expect(q('caisse-total-ESPECES')?.textContent).toContain(`${formaterMillimes(41500)} DT`);
    expect(q('caisse-total-CHEQUE')?.textContent).toContain(`${formaterMillimes(11500)} DT`);
    expect(q('caisse-total-VIREMENT')?.textContent).toContain(`${formaterMillimes(11500)} DT`);
    expect(q('caisse-total-general')?.textContent).toContain(`${formaterMillimes(64500)} DT`);
    expect(el.textContent).toContain('Espèces');
    expect(el.textContent).not.toMatch(/\b(caisse|mode|devise|error|common)\.[A-Za-z]/);
  });

  it('chaque ligne : patient, mode, montant ; les montants et totaux sont en dir=ltr (classe montant)', async () => {
    await monter();
    const l = q(`caisse-ligne-${ID_PAIEMENT}`)!;
    expect(l.textContent).toContain('Fictif');
    expect(l.textContent).toContain('Espèces');
    expect(l.textContent).toContain('15,000 DT');
    expect(l.querySelector('.montant')).toBeTruthy();
    expect(q('caisse-total-general')?.className).toContain('montant');
  });

  it('une annulation s\'affiche EN NÉGATIF, marquée « Annulation »', async () => {
    await monter(caisse({
      totauxParMode: { ESPECES: 0, CHEQUE: 0, VIREMENT: 0 }, totalGeneralMillimes: 0,
      lignes: [
        { paiement: paiement(), patient: { id: 'p', nom: 'Fictif', prenom: 'Amel' } },
        { paiement: annulation(), patient: { id: 'p', nom: 'Fictif', prenom: 'Amel' } },
      ],
    }));
    const l = q(`caisse-ligne-${ID_PAIEMENT_ANNUL}`)!;
    expect(l.textContent).toContain('-15,000 DT');
    expect(l.textContent).toContain('Annulation');
    expect(l.classList).toContain('annulation');
    expect(q(`caisse-ligne-${ID_PAIEMENT}`)?.textContent).not.toContain('-15,000');
  });

  it('journée sans encaissement : message dédié, totaux à 0', async () => {
    await monter(caisse({ totauxParMode: { ESPECES: 0, CHEQUE: 0, VIREMENT: 0 }, totalGeneralMillimes: 0, lignes: [] }));
    expect(q('caisse-vide')).toBeTruthy();
    expect(q('caisse-vide')?.getAttribute('data-code')).toBe('CAISSE_JOUR');
    expect(q('etat-vide-titre')?.textContent).toContain('Aucun encaissement ce jour-là');
    expect(q('caisse-vide-agenda')?.textContent?.trim()).toBe("Ouvrir l'agenda");
    expect(q('caisse-total-general')?.textContent).toContain('0,000 DT');
  });

  it('choisir un autre jour : nouvelle requête avec ce jour', async () => {
    await monter();
    await choisirDate('2026-12-06');
    const r = requete();
    expect(r.request.params.get('date')).toBe('2026-12-06');
    r.flush(caisse({ date: '2026-12-06', lignes: [] }));
    await maj();
    expect(q<HTMLInputElement>('caisse-date')!.value).toBe('2026-12-06');
  });

  it('jour précédent, jour suivant et aujourd\'hui (un clic chacun, tablette)', async () => {
    await monter(caisse({ date: aujourdhui }));
    q<HTMLButtonElement>('caisse-precedent')!.click();
    const veille = requete();
    const attendu = new Date(Date.parse(`${aujourdhui}T00:00:00Z`) - 86_400_000).toISOString().slice(0, 10);
    expect(veille.request.params.get('date')).toBe(attendu);
    veille.flush(caisse({ date: attendu }));
    await maj();
    q<HTMLButtonElement>('caisse-suivant')!.click();
    requete().flush(caisse({ date: aujourdhui }));
    await maj();
    q<HTMLButtonElement>('caisse-precedent')!.click();
    requete().flush(caisse({ date: attendu }));
    await maj();
    q<HTMLButtonElement>('caisse-aujourdhui')!.click();
    expect(requete().request.params.get('date')).toBe(aujourdhui);
  });

  it('date hors 2000..2100 ou vide : message, AUCUNE requête (le serveur répondrait 400)', async () => {
    await monter();
    for (const v of ['1999-12-31', '2101-01-01', '']) {
      await choisirDate(v);
      expect(q('caisse-date-erreur'), v).toBeTruthy();
    }
    http.expectNone((r) => r.url === URL_CAISSE);
    await choisirDate('2026-12-05');
    expect(q('caisse-date-erreur')).toBeNull();
    requete().flush(caisse({ date: '2026-12-05' }));
  });

  it('403 / erreur réseau : message traduit et Réessayer relit la même date', async () => {
    await monter(null);
    requete().flush({ status: 403, code: 'ACCES_REFUSE' }, { status: 403, statusText: 'Forbidden' });
    await maj();
    expect(q('caisse-erreur')?.textContent).toContain('pas le droit');
    q<HTMLButtonElement>('caisse-reessayer')!.click();
    requete().flush(caisse());
    await maj();
    expect(q('caisse-erreur')).toBeNull();
  });

  it('une réponse tardive d\'un jour abandonné ne remplace pas la caisse du jour choisi ensuite', async () => {
    await monter(null);
    const premiere = requete();
    await choisirDate('2026-12-02');
    const seconde = requete();
    seconde.flush(caisse({ date: '2026-12-02', totalGeneralMillimes: 2000, totauxParMode: { ESPECES: 2000, CHEQUE: 0, VIREMENT: 0 } }));
    await maj();
    premiere.flush(caisse({ date: aujourdhui, totalGeneralMillimes: 9000 }));
    await maj();
    expect(q('caisse-total-general')?.textContent).toContain('2,000 DT');
  });

  it('la zone des totaux est une région aria-live (annonce du changement de jour)', async () => {
    await monter();
    expect(q('caisse-resultat')?.getAttribute('aria-live')).toBe('polite');
  });
});
