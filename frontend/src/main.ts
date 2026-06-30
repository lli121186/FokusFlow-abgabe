
import { bootstrapApplication } from '@angular/platform-browser';
import { AppComponent } from './app/app.component';
// Use the centralized application providers (router, store, translate, http, interceptors)
import { appConfig } from './app/app.config';
bootstrapApplication(AppComponent, appConfig)
  .then(() => console.log('[bootstrap] application bootstrapped'))
  .catch((err) => {
    console.error('[bootstrap] bootstrap failed', err);
  });
