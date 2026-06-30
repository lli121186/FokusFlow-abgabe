import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse, HttpRequest, provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { throwError } from 'rxjs';
import { authInterceptor } from './auth.interceptor';
import { AuthService } from './auth.service';
import { WorkspaceService } from './workspace.service';

describe('authInterceptor', () => {
  let authService: jasmine.SpyObj<AuthService>;
  let workspaceService: jasmine.SpyObj<WorkspaceService>;
  let router: jasmine.SpyObj<Router>;

  beforeEach(() => {
    authService = jasmine.createSpyObj<AuthService>('AuthService', ['logout']);
    workspaceService = jasmine.createSpyObj<WorkspaceService>('WorkspaceService', ['getCurrentWorkspaceId']);
    router = jasmine.createSpyObj<Router>('Router', ['navigateByUrl']);

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: authService },
        { provide: WorkspaceService, useValue: workspaceService },
        { provide: Router, useValue: router },
      ],
    });
  });

  it('should send cookies and workspace header but never inject an Authorization header', done => {
    workspaceService.getCurrentWorkspaceId.and.returnValue('team-alpha');
    const request = new HttpRequest('GET', '/api/v1/focus-blocks');

    TestBed.runInInjectionContext(() => {
      authInterceptor(request, req => {
        expect(req.withCredentials).toBeTrue();
        expect(req.headers.get('X-Workspace-Id')).toBe('team-alpha');
        expect(req.headers.has('Authorization')).toBeFalse();
        done();
        return throwError(() => new Error('stop'));
      }).subscribe({ error: () => undefined });
    });
  });

  it('should logout and navigate to login on 401 responses', done => {
    workspaceService.getCurrentWorkspaceId.and.returnValue(null);
    const request = new HttpRequest('GET', '/api/v1/protected');
    const unauthorized = new HttpErrorResponse({ status: 401, statusText: 'Unauthorized' });

    TestBed.runInInjectionContext(() => {
      authInterceptor(request, () => throwError(() => unauthorized)).subscribe({
        next: () => fail('expected an error'),
        error: err => {
          expect(err).toBe(unauthorized);
          expect(authService.logout).toHaveBeenCalled();
          expect(router.navigateByUrl).toHaveBeenCalledWith('/login');
          done();
        }
      });
    });
  });

  it('should not logout on non-auth HTTP errors', done => {
    workspaceService.getCurrentWorkspaceId.and.returnValue(null);
    const request = new HttpRequest('GET', '/api/v1/protected');
    const serverError = new HttpErrorResponse({ status: 500, statusText: 'Server Error' });

    TestBed.runInInjectionContext(() => {
      authInterceptor(request, () => throwError(() => serverError)).subscribe({
        next: () => fail('expected an error'),
        error: () => {
          expect(authService.logout).not.toHaveBeenCalled();
          expect(router.navigateByUrl).not.toHaveBeenCalled();
          done();
        }
      });
    });
  });
});
