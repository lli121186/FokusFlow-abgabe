import { Component, inject, ViewEncapsulation } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { TranslateModule } from '@ngx-translate/core';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { FocusRealtimeService } from '../../core/focus-realtime.service';
import { Store } from '@ngrx/store';
import * as PrefActions from '../../store/preferences/preferences.actions';
import * as FocusActions from '../../store/focus/focus.actions';
import * as RefActions from '../../store/reflections/reflections.actions';
import * as GoalsActions from '../../store/goals/goals.actions';

@Component({
  standalone: true,
  selector: 'app-login',
  imports: [CommonModule, FormsModule, RouterLink, TranslateModule],
  templateUrl: './login.component.html',
  styleUrls: ['./login.component.scss'],
  encapsulation: ViewEncapsulation.None
})
export class LoginComponent {
  email = '';
  password = '';
  error = '';

  private auth = inject(AuthService);
  private router = inject(Router);
  private realtimeService = inject(FocusRealtimeService);
  private store = inject(Store);

  async submit(): Promise<void> {
    try {
      await this.auth.login(this.email, this.password);
      // Initialize real-time connection after successful login
      this.realtimeService.connect();
      // Fetch user data after login
      this.store.dispatch(PrefActions.loadPreferences());
      this.store.dispatch(FocusActions.loadFocus());
      this.store.dispatch(RefActions.loadReflections());
      this.store.dispatch(GoalsActions.loadGoals({}));
      this.router.navigateByUrl('/');
    } catch (error: any) {
      this.error = error?.error?.message || 'Login failed';
    }
  }
}