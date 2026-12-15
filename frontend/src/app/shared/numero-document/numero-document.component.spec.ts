import { TestBed } from '@angular/core/testing';
import { NumeroDocumentComponent } from './numero-document.component';

describe('NumeroDocumentComponent (numéro de facture, de reçu ou d\'avoir)', () => {
  function monter(numero: string) {
    const fixture = TestBed.createComponent(NumeroDocumentComponent);
    fixture.componentRef.setInput('numero', numero);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('affiche le numéro TEL QUEL dans un <bdi dir="ltr"> (lisible dans une phrase arabe)', () => {
    const el = monter('E-0001/2026');
    const bdi = el.querySelector('bdi');
    expect(bdi?.getAttribute('dir')).toBe('ltr');
    expect(bdi?.textContent?.trim()).toBe('E-0001/2026');
  });

  it('ne transforme jamais le numéro (réel, reçu)', () => {
    expect(monter('0001/2026').textContent?.trim()).toBe('0001/2026');
    expect(monter('R-0012/2026').textContent?.trim()).toBe('R-0012/2026');
  });
});
