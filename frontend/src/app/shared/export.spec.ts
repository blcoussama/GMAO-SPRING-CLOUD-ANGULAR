import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Export } from './export';

describe('Export', () => {
  it("demande le fichier avec les filtres de l'écran, puis l'enregistre", async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    URL.createObjectURL = vi.fn(() => 'blob:essai');
    URL.revokeObjectURL = vi.fn();
    const clic = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => undefined);
    const ecran = TestBed.createComponent(Export);
    ecran.componentRef.setInput('chemin', 'analytics/stock');
    ecran.componentRef.setInput('filtres', { debut: '2026-01', fin: '2026-12', atelierId: null });
    await ecran.whenStable();

    ecran.nativeElement.querySelectorAll('button')[1].click();
    const appel = TestBed.inject(HttpTestingController).expectOne((r) =>
      r.url.endsWith('/analytics/stock/export'),
    );
    expect(appel.request.params.toString()).toBe('debut=2026-01&fin=2026-12&format=PDF');
    appel.flush(new Blob(['%PDF']));
    await ecran.whenStable();

    expect(clic.mock.contexts[0]).toHaveProperty('download', 'stock.pdf');
    expect(URL.revokeObjectURL).toHaveBeenCalledWith('blob:essai');
  });
});
