import { TestBed } from '@angular/core/testing';
import { AuthService } from './auth.service';

describe('AuthService', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('ne redirige pas et le signale quand Keycloak est injoignable', async () => {
    vi.stubGlobal('fetch', () => Promise.reject(new TypeError('Failed to fetch')));
    const auth = TestBed.inject(AuthService);
    await expect(auth.init()).resolves.toBeUndefined();
    expect(auth.unreachable()).toBe(true);
  });
});
