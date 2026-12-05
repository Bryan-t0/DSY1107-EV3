import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { App } from './app';
describe('App', () => {
  beforeEach(async () => { await TestBed.configureTestingModule({imports: [App], providers: [provideHttpClient(), provideHttpClientTesting()]}).compileComponents(); });
  it('mantiene el inicio con Cognito como valor por defecto', () => {
    const app = TestBed.createComponent(App).componentInstance;
    expect(app.modoLocal).toBe(false);
    expect(app.titulo).toBe('Pedidos360');
  });
});
