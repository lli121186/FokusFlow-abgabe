import { Injectable, inject } from '@angular/core';
import {
  HttpEvent,
  HttpHandler,
  HttpInterceptor,
  HttpRequest,
  HttpErrorResponse,
  HttpHandlerFn,
  HttpInterceptorFn
} from '@angular/common/http';
import { Observable, throwError } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { Router } from '@angular/router';
import { AuthService } from './auth.service';
import { WorkspaceService } from './workspace.service';

@Injectable()
export class AuthInterceptor implements HttpInterceptor {
  constructor(private auth: AuthService, private router: Router) {}

  intercept(req: HttpRequest<any>, next: HttpHandler): Observable<HttpEvent<any>> {
    // Send credentials so the HttpOnly cookie is included in cross-origin requests
    const authReq = req.clone({ withCredentials: true });

    return next.handle(authReq).pipe(
      catchError((err: HttpErrorResponse) => {
        if (err.status === 401) {
          try { this.auth.logout(); } catch (error) {
            console.warn('logout in interceptor failed', error);
          }
          try { this.router.navigateByUrl('/login'); } catch (error) {
            console.warn('navigate to login in interceptor failed', error);
          }
        }
        return throwError(() => err);
      })
    );
  }
}

// Functional interceptor compatible with `withInterceptors` provider
import { HttpRequest as HttpRequestFn } from '@angular/common/http';

export const authInterceptor: HttpInterceptorFn = (req: HttpRequestFn<any>, next: HttpHandlerFn) => {
  const authService = inject(AuthService);
  const workspaceService = inject(WorkspaceService);
  const router = inject(Router);

  const headers: Record<string, string> = {};
  const workspaceId = workspaceService.getCurrentWorkspaceId();
  if (workspaceId) {
    headers['X-Workspace-Id'] = workspaceId;
  }

  // Send withCredentials so the HttpOnly cookie is included in cross-origin requests.
  // No Authorization header is added — the backend reads the JWT from the cookie.
  const authReq = Object.keys(headers).length
    ? req.clone({ withCredentials: true, setHeaders: headers })
    : req.clone({ withCredentials: true });

  return next(authReq).pipe(
    catchError((err: HttpErrorResponse) => {
      if (err.status === 401) {
        try { authService.logout(); } catch (error) {
          console.warn('logout in functional interceptor failed', error);
        }
        try { router.navigateByUrl('/login'); } catch (error) {
          console.warn('navigate to login in functional interceptor failed', error);
        }
      }
      return throwError(() => err);
    })
  );
};
