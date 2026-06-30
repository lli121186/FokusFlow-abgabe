import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { environment } from '../../environments/environment';

export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  userId: string;
  refreshToken: string;
}

export interface RegisterResponse {
  message: string;
  email: string;
  id: string;
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private http = inject(HttpClient);
  private readonly emailKey = 'ff_email';

  async login(email: string, password: string): Promise<LoginResponse> {
    const res = await firstValueFrom(
      this.http.post<LoginResponse>(
        `${environment.apiUrl}/auth/login`,
        { email, password },
        { withCredentials: true }
      )
    );

    // Store only the email for display purposes (not the token)
    localStorage.setItem(this.emailKey, email);

    return res;
  }

  async register(username: string, email: string, password: string): Promise<RegisterResponse> {
    return firstValueFrom(
      this.http.post<RegisterResponse>(
        `${environment.apiUrl}/auth/register`,
        { username, email, password }
      )
    );
  }

  logout(): void {
    localStorage.removeItem(this.emailKey);
  }

  isLoggedIn(): boolean {
    return !!localStorage.getItem(this.emailKey);
  }

  getUser(): string {
    return localStorage.getItem(this.emailKey) || '';
  }

  getUserLabel(): string {
    const email = this.getUser();
    if (!email) return 'Test User';
    const at = email.indexOf('@');
    return at > 0 ? email.substring(0, at) : email;
  }
}
