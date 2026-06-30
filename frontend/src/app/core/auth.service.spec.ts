import { TestBed } from '@angular/core/testing';
import { AuthService } from './auth.service';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { environment } from '../../environments/environment';

describe('AuthService', () => {
    let service: AuthService;
    let httpMock: HttpTestingController;

    beforeEach(() => {
        localStorage.clear();
        TestBed.configureTestingModule({
            providers: [
                provideHttpClient(),
                provideHttpClientTesting()
            ]
        });
        service = TestBed.inject(AuthService);
        httpMock = TestBed.inject(HttpTestingController);
    });

    afterEach(() => {
        httpMock.verify();
        localStorage.clear();
    });

    it('should create an instance', () => {
        expect(service).toBeTruthy();
    });

    it('login should call backend with credentials and store only display email', async () => {
        const promise = service.login('livio@example.com', 'Secret123!');

        const req = httpMock.expectOne(`${environment.apiUrl}/auth/login`);
        expect(req.request.method).toBe('POST');
        expect(req.request.withCredentials).toBeTrue();
        expect(req.request.body).toEqual({ email: 'livio@example.com', password: 'Secret123!' });

        req.flush({ accessToken: 'server-token', userId: 'user-1' });
        await expectAsync(promise).toBeResolved();

        expect(localStorage.getItem('ff_email')).toBe('livio@example.com');
        expect(localStorage.getItem('accessToken')).toBeNull();
        expect(localStorage.getItem('refreshToken')).toBeNull();
    });

    it('register should send username email and password without storing auth state', async () => {
        const promise = service.register('Livio', 'livio@example.com', 'Secret123!');

        const req = httpMock.expectOne(`${environment.apiUrl}/auth/register`);
        expect(req.request.method).toBe('POST');
        expect(req.request.body).toEqual({
            username: 'Livio',
            email: 'livio@example.com',
            password: 'Secret123!'
        });

        req.flush({ id: 'user-1', email: 'livio@example.com' });
        await expectAsync(promise).toBeResolved();

        expect(service.isLoggedIn()).toBeFalse();
    });

    it('logout should clear only the local display identity', () => {
        localStorage.setItem('ff_email', 'livio@example.com');

        service.logout();

        expect(service.isLoggedIn()).toBeFalse();
        expect(service.getUser()).toBe('');
    });
});
