import { Component, ViewEncapsulation, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { HttpClient, HttpClientModule } from '@angular/common/http';
import { TranslateModule } from '@ngx-translate/core';
import { environment } from '../../../environments/environment';

@Component({
  standalone: true,
  selector: 'app-register',
  imports: [CommonModule, FormsModule, RouterLink, HttpClientModule, TranslateModule],
  templateUrl: './register.component.html',
  styleUrls: ['./register.component.scss'],
  encapsulation: ViewEncapsulation.None
})
export class RegisterComponent {
  username = '';
  email = '';
  password = '';
  repeatPassword = '';
  error = '';

  private router = inject(Router);
  private http = inject(HttpClient);

  submit(): void {
    if (!this.email || !this.password || !this.username) {
      this.error = 'Bitte alle Felder ausfüllen.';
      return;
    }
    if (this.password !== this.repeatPassword) {
      this.error = 'Passwörter stimmen nicht überein.';
      return;
    }
    // Call backend register endpoint
    this.error = '';
    this.http.post<any>(`${environment.apiUrl}/auth/register`, { username: this.username, email: this.email, password: this.password })
      .subscribe({
        next: () => this.router.navigateByUrl('/login'),
        error: (err: any) => {
          console.error('Register error', err);
          // Handle different error statuses
          if (err.status === 409) {
            this.error = 'Diese E-Mail wird bereits verwendet. Bitte verwenden Sie eine andere.';
          } else if (err.status === 400) {
            this.error = err?.error?.message || 'Ungültige Eingabedaten.';
          } else {
            this.error = err?.error?.message || 'Registrierung fehlgeschlagen.';
          }
        }
      });
  }
}