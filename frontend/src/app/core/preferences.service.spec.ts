import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { PreferencesService } from './preferences.service';
import { environment } from '../../environments/environment';

describe('PreferencesService', () => {
  let service: PreferencesService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        PreferencesService,
      ],
    });
    service = TestBed.inject(PreferencesService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('getMyPreferences should read the authenticated /me endpoint', async () => {
    const promise = service.getMyPreferences();

    const req = httpMock.expectOne(`${environment.apiUrl}/api/v1/preferences/me`);
    expect(req.request.method).toBe('GET');
    req.flush({ userId: 'user-1', language: 'de', theme: 'light' });

    await expectAsync(promise).toBeResolvedTo(jasmine.objectContaining({
      language: 'de',
      theme: 'light'
    }));
  });

  it('saveMyPreferences should update the authenticated /me endpoint', async () => {
    const payload = { language: 'fr', theme: 'dark', notificationsEnabled: true };
    const promise = service.saveMyPreferences(payload);

    const req = httpMock.expectOne(`${environment.apiUrl}/api/v1/preferences/me`);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual(payload);
    req.flush({ ...payload });

    await expectAsync(promise).toBeResolved();
  });
});
