import { Component, OnInit, ViewEncapsulation, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { TranslateModule } from '@ngx-translate/core';
import { Store } from '@ngrx/store';
import * as PrefActions from '../../store/preferences/preferences.actions';
import * as PrefSelectors from '../../store/preferences/preferences.selectors';
import { AuthService } from '../../core/auth.service';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../../environments/environment';
import { firstValueFrom } from 'rxjs';

@Component({
  standalone: true,
  selector: 'app-preferences',
  imports: [CommonModule, FormsModule, TranslateModule],
  templateUrl: './preferences.component.html',
  styleUrls: ['./preferences.component.scss'],
  encapsulation: ViewEncapsulation.None
})
export class PreferencesComponent implements OnInit {
  private store = inject(Store);
  private authService = inject(AuthService);
  private http = inject(HttpClient);
  
  model$ = this.store.select(PrefSelectors.selectMyPreferences);
  model: any = {
    name: '',
    email: '',
    phoneNumber: '',
    notifyEmail: '',
    notifications: { email: false, push: false, sms: false }
  };
  
  passwordModel = {
    currentPassword: '',
    newPassword: '',
    confirmPassword: ''
  };

  ngOnInit() {
    this.store.dispatch(PrefActions.loadPreferences());
    
    // Load user email from AuthService
    const userEmail = this.authService.getUser();
    const userName = this.authService.getUserLabel();
    
    this.model$.subscribe(m => {
      if (m) {
        // Parse notifications if it's a JSON string
        let notifications = m.notifications;
        if (typeof notifications === 'string') {
          try {
            notifications = JSON.parse(notifications);
          } catch (e) {
            console.warn('Failed to parse notifications JSON:', e);
            notifications = { email: !!m.notifyEmail, push: false, sms: false };
          }
        }
        // ensure notification structure exists for binding
        if (!notifications) notifications = { email: !!m.notifyEmail, push: false, sms: false };
        
        // Load name/email from preferences or fallback to auth service
        this.model = { 
          ...m, 
          notifications,
          name: (m as any).name || userName || '', 
          email: (m as any).email || m.notifyEmail || userEmail || '' 
        };
      } else {
        // If no preferences exist yet, use auth service data
        this.model.name = userName;
        this.model.email = userEmail;
      }
    });
  }

  save() {
    this.store.dispatch(PrefActions.savePreferences({ prefs: this.model }));
    alert('Gespeichert!');
  }
  
  async changePassword() {
    if (this.passwordModel.newPassword !== this.passwordModel.confirmPassword) {
      alert('Die Passwörter stimmen nicht überein!');
      return;
    }
    
    if (this.passwordModel.newPassword.length < 6) {
      alert('Das Passwort muss mindestens 6 Zeichen lang sein!');
      return;
    }
    
    try {
      await firstValueFrom(
        this.http.post(`${environment.apiUrl}/auth/change-password`, {
          currentPassword: this.passwordModel.currentPassword,
          newPassword: this.passwordModel.newPassword
        })
      );
      
      alert('Passwort erfolgreich geändert!');
      this.passwordModel = { currentPassword: '', newPassword: '', confirmPassword: '' };
    } catch (error: any) {
      alert('Fehler beim Ändern des Passworts: ' + (error?.error?.message || 'Unbekannter Fehler'));
    }
  }
}
