import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ProcedimentosService } from './procedimentos.service';

const URL = '/api/procedimentos';
const CATALOGO = [
  { codigo: 'AVALIACAO', nome: 'Avaliação', minutos: 20 },
  { codigo: 'CANAL', nome: 'Canal', minutos: 40 },
];

describe('ProcedimentosService', () => {
  let http: HttpTestingController;
  let service: ProcedimentosService;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ProcedimentosService);
  });

  it('carrega o catálogo uma vez só, mesmo com várias chamadas', () => {
    service.carregar();
    service.carregar();
    http.expectOne(URL).flush(CATALOGO);
    service.carregar();
    http.expectNone(URL);

    expect(service.lista()).toEqual(CATALOGO);
    expect(service.carregado()).toBe(true);
  });

  it('nomeDe e minutosDe usam o catálogo; código desconhecido mostra o próprio código', () => {
    service.carregar();
    http.expectOne(URL).flush(CATALOGO);

    expect(service.nomeDe('CANAL')).toBe('Canal');
    expect(service.minutosDe('CANAL')).toBe(40);
    expect(service.nomeDe('CLAREAMENTO')).toBe('CLAREAMENTO');
    expect(service.minutosDe('CLAREAMENTO')).toBeUndefined();
    expect(service.nomeDe(undefined)).toBe('');
  });

  it('antes de carregar, mostra o código; depois de uma falha, tenta de novo na próxima chamada', () => {
    expect(service.nomeDe('CANAL')).toBe('CANAL');

    service.carregar();
    http.expectOne(URL).flush(null, { status: 500, statusText: 'Erro' });
    expect(service.carregado()).toBe(false);

    service.carregar();
    http.expectOne(URL).flush(CATALOGO);
    expect(service.carregado()).toBe(true);
  });
});
