import { ApplicationConfig, importProvidersFrom } from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideRouter, withEnabledBlockingInitialNavigation } from '@angular/router';
import { routes } from './app.routes';
import { authInterceptor } from './core/auth.interceptor';
import { workspaceInterceptor } from './core/workspace.interceptor';
import { provideStore } from '@ngrx/store';
import { provideEffects } from '@ngrx/effects';
import { provideStoreDevtools } from '@ngrx/store-devtools';
import { environment } from '../environments/environment';
import { focusReducer } from './store/focus/focus.reducer';
import { FocusEffects } from './store/focus/focus.effects';
import { weeksReducer } from './store/weeks/weeks.reducer';
import { WeeksEffects } from './store/weeks/weeks.effects';
import { plansReducer } from './store/plans/plans.reducer';
import { PlansEffects } from './store/plans/plans.effects';
import { analyticsReducer } from './store/analytics/analytics.reducer';
import { AnalyticsEffects } from './store/analytics/analytics.effects';
import { reflectionsReducer } from './store/reflections/reflections.reducer';
import { ReflectionsEffects } from './store/reflections/reflections.effects';
import { preferencesReducer } from './store/preferences/preferences.reducer';
import { PreferencesEffects } from './store/preferences/preferences.effects';
import { goalsReducer } from './store/goals/goals.reducer';
import { GoalsEffects } from './store/goals/goals.effects';
import { TranslateLoader, TranslateModule } from '@ngx-translate/core';
import { TranslateHttpLoader } from '@ngx-translate/http-loader';
import { HttpClient } from '@angular/common/http';

// Factory for ngx-translate http loader
export function HttpLoaderFactory(http: HttpClient) {
  return new TranslateHttpLoader(http, '/assets/i18n/', '.json');
}

export const appConfig: ApplicationConfig = {
  providers: [
    provideHttpClient(withInterceptors([authInterceptor, workspaceInterceptor])),
    provideRouter(routes, withEnabledBlockingInitialNavigation()),
    // NgRx root providers with feature reducers registered
    provideStore({
      focus: focusReducer,
      plans: plansReducer,
      analytics: analyticsReducer,
      reflections: reflectionsReducer,
      preferences: preferencesReducer,
      weeks: weeksReducer,
      goals: goalsReducer
    }),
    provideEffects([FocusEffects, PlansEffects, AnalyticsEffects, ReflectionsEffects, PreferencesEffects, WeeksEffects, GoalsEffects]),
    // Devtools only enabled in non-production
    provideStoreDevtools({ maxAge: 25, logOnly: environment.production })
    ,
    // ngx-translate runtime provider: loads JSON files from /assets/i18n/{lang}.json
    importProvidersFrom(
      TranslateModule.forRoot({
        loader: {
          provide: TranslateLoader,
          useFactory: HttpLoaderFactory,
          deps: [HttpClient]
        }
      })
    )
  ]
};
