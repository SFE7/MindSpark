import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { KeycloakAuth } from './keycloak-auth';

describe('KeycloakAuth', () => {
  let service: KeycloakAuth;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    service = TestBed.inject(KeycloakAuth);
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  it('calls keycloak login with UPDATE_PASSWORD action on updatePassword()', async () => {
    const loginSpy = vi.spyOn((service as any).keycloak, 'login').mockResolvedValue(undefined);
    await service.updatePassword();
    expect(loginSpy).toHaveBeenCalledWith({ action: 'UPDATE_PASSWORD' });
  });

  it('calls keycloak login with delete_account action on deleteAccount()', async () => {
    const loginSpy = vi.spyOn((service as any).keycloak, 'login').mockResolvedValue(undefined);
    await service.deleteAccount();
    expect(loginSpy).toHaveBeenCalledWith({ action: 'delete_account' });
  });
});
