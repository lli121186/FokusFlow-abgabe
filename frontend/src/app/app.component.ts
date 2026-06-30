import { Component, inject, AfterViewInit, OnDestroy, ViewChild } from '@angular/core';
import { Router, NavigationEnd, RouterLink, RouterOutlet } from '@angular/router';
import { CommonModule } from '@angular/common';
import { TranslateModule, TranslateService } from '@ngx-translate/core';
import { filter } from 'rxjs/operators';
import { AuthService } from './core/auth.service';
import { NotificationsService } from './core/notifications.service';
import { Store } from '@ngrx/store';
import * as PrefSelectors from './store/preferences/preferences.selectors';
import { Subscription } from 'rxjs';
import { WorkspaceService } from './core/workspace.service';
import { FocusRealtimeService } from './core/focus-realtime.service';
import { NotificationsPanelComponent } from './shared/notifications-panel/notifications-panel.component';
import * as PrefActions from './store/preferences/preferences.actions';
import * as FocusActions from './store/focus/focus.actions';
import * as RefActions from './store/reflections/reflections.actions';
import * as GoalsActions from './store/goals/goals.actions';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, RouterOutlet, RouterLink, TranslateModule, NotificationsPanelComponent],
  templateUrl: './app.component.html',
  styleUrls: ['./app.component.scss']
})
export class AppComponent implements AfterViewInit, OnDestroy {
  auth = inject(AuthService);
  private router = inject(Router);
  private store = inject(Store);
  private translate = inject(TranslateService);
  private workspace = inject(WorkspaceService);
  private realtimeService = inject(FocusRealtimeService);
  notifications = inject(NotificationsService);
  prefs$ = this.store.select(PrefSelectors.selectMyPreferences);
  workspaces$ = this.workspace.workspaces$;
  currentWorkspace$ = this.workspace.currentWorkspace$;
  private subs = new Subscription();
  showNotifications = false;
  showUserMenu = false;
  showWorkspaceModal = false;

  @ViewChild(NotificationsPanelComponent) notificationsPanel?: NotificationsPanelComponent;

  currentLang = 'en';
  workspaceLoading = true;
  workspaceSubmitting = false;
  workspaceError = '';
  newWorkspaceName = '';
  newWorkspaceKind: 'personal' | 'family' | 'team' = 'family';
  inviteEmails = '';
  inviteSubmitting = false;
  inviteError = '';

  currentTitle = '';
  currentSubtitle = '';
  private currentPageKey: 'home' | 'focus' | 'reflections' | 'preferences' | 'analytics' = 'home';
  private outletActivated = false;
  private manualNavTried = false;

  constructor() {
    // Setup translations default
    try {
      this.translate.addLangs(['en', 'fr', 'de']);
      this.translate.setDefaultLang('en');
      const browserLang = this.translate.getBrowserLang();
      if (browserLang && ['en', 'fr', 'de'].includes(browserLang)) {
        this.currentLang = browserLang;
        this.translate.use(browserLang);
      } else {
        this.translate.use('en');
      }
    } catch (err) {
      console.warn('[AppComponent] translate init failed', err);
    }
    this.setTitlesFromKey();
    // Only log concise router events to reduce console noise
    this.router.events.pipe(filter(e => e instanceof NavigationEnd)).subscribe((e: NavigationEnd) => {
      const url = e.urlAfterRedirects || e.url;
      this.updateTitles(url);
    });

    // close notifications panel on navigation
    this.subs.add(
      this.router.events.pipe(filter(e => e instanceof NavigationEnd)).subscribe(() => this.showNotifications = false)
    );

    // React to language changes for title/subtitle
    this.subs.add(
      this.translate.onLangChange.subscribe(() => this.setTitlesFromKey())
    );

    // Bootstrap workspaces (uses backend when available, otherwise a local fallback)
    this.workspace.bootstrap().finally(() => this.workspaceLoading = false);
    try {
      // Minimal router debug: current url only
    } catch (err) {
      console.error('[AppComponent] router debug failed', err);
    }
  }

  ngAfterViewInit(): void {
    // Auto-fetch data and connect SSE if already logged in (page refresh)
    if (this.auth.isLoggedIn()) {
      try {
        this.realtimeService.connect();
        this.store.dispatch(PrefActions.loadPreferences());
        this.store.dispatch(FocusActions.loadFocus());
        // Ensure Today view has data ready (reflections + local goals)
        this.store.dispatch(RefActions.loadReflections());
        this.store.dispatch(GoalsActions.loadGoals({}));
      } catch (err) {
        console.warn('[AppComponent] post-login bootstrap failed', err);
      }
    }

    // If the router already navigated before the outlet was attached, force a re-navigation once
    setTimeout(() => {
      try {
        if (!this.outletActivated && !this.manualNavTried) {
          this.manualNavTried = true;
          const target = this.router.url || '/';
          this.router.navigateByUrl(target).catch(err => console.error('[AppComponent] re-navigate error', err));
        }
      } catch (err) {
        console.error('[AppComponent] AfterViewInit failed', err);
      }
    }, 0);

    // Pragmatic fallback: ensure unauthenticated users land on /login so the auth-layout's
    // router-outlet is actually used. This avoids rare cases where initial navigation
    // completes before the auth outlet is attached to the DOM.
    setTimeout(() => {
      try {
        if (!this.auth.isLoggedIn()) {
          const current = this.router.url || '/';
          if (current !== '/login' && current !== '/register') {
            this.router.navigateByUrl('/login').catch(err => console.error('[AppComponent] navigate to login failed', err));
          }
        }
      } catch (err) {
        console.error('[AppComponent] AfterViewInit fallback failed', err);
      }
    }, 50);
  }

  changeLang(lang: string) {
    this.currentLang = lang;
    try { this.translate.use(lang); } catch (err) { console.error('changeLang failed', err); }
  }

  toggleNotificationsPanel() {
    this.notificationsPanel?.togglePanel();
  }

  private updateTitles(url: string) {
    if (url.startsWith('/focus')) {
      this.currentPageKey = 'focus';
    } else if (url.startsWith('/reflections')) {
      this.currentPageKey = 'reflections';
    } else if (url.startsWith('/preferences')) {
      this.currentPageKey = 'preferences';
    } else if (url.startsWith('/analytics')) {
      this.currentPageKey = 'analytics';
    } else {
      this.currentPageKey = 'home';
    }
    this.setTitlesFromKey();
  }

  private setTitlesFromKey() {
    const titleKey = `APP.TITLE.${this.currentPageKey.toUpperCase()}`;
    const subtitleKey = `APP.SUBTITLE.${this.currentPageKey.toUpperCase()}`;
    this.currentTitle = this.translate.instant(titleKey);
    this.currentSubtitle = this.translate.instant(subtitleKey);
  }

  logout() {
    this.realtimeService.disconnect();
    this.auth.logout();
  }

  logoutAndClose() {
    this.showUserMenu = false;
    this.realtimeService.disconnect();
    this.auth.logout();
    try { this.router.navigateByUrl('/login'); } catch (e) { console.warn('navigate after logout failed', e); }
  }

  toggleUserMenu() {
    this.showUserMenu = !this.showUserMenu;
  }

  openWorkspaceModal() {
    this.showWorkspaceModal = true;
  }

  closeWorkspaceModal() {
    this.showWorkspaceModal = false;
  }

  selectWorkspace(id: string) {
    this.workspace.selectWorkspace(id);
    this.closeWorkspaceModal();
    // Reload the page so all views fetch data for the new workspace
    window.location.reload();
  }

  async submitWorkspace() {
    this.workspaceError = '';
    if (!this.newWorkspaceName.trim()) {
      this.workspaceError = this.translate.instant('WORKSPACE.NAME_REQUIRED');
      return;
    }
    this.workspaceSubmitting = true;
    try {
      await this.workspace.createWorkspace(this.newWorkspaceName, this.newWorkspaceKind);
      this.newWorkspaceName = '';
      this.newWorkspaceKind = 'family';
      this.closeWorkspaceModal();
    } catch (err: any) {
      this.workspaceError = err?.message || this.translate.instant('WORKSPACE.ERROR');
    } finally {
      this.workspaceSubmitting = false;
    }
  }

  async submitInvites() {
    this.inviteError = '';
    const trimmed = (this.inviteEmails || '').trim();
    if (!trimmed) {
      this.inviteError = this.translate.instant('WORKSPACE.INVITE_REQUIRED');
      return;
    }
    this.inviteSubmitting = true;
    try {
      await this.workspace.inviteByEmail(trimmed);
      this.inviteEmails = '';
    } catch (err: any) {
      this.inviteError = err?.message || this.translate.instant('WORKSPACE.ERROR');
    } finally {
      this.inviteSubmitting = false;
    }
  }

  onActivate(component: unknown): void {
    this.outletActivated = true;
  }

  onDeactivate(component: unknown): void {
  }

  toggleNotifications() {
    this.showNotifications = !this.showNotifications;
  }

  closeNotifications() {
    this.showNotifications = false;
  }

  ngOnDestroy(): void {
    this.subs.unsubscribe();
  }
}