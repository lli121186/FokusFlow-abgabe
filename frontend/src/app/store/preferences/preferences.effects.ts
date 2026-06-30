import { Injectable } from '@angular/core';
import { Actions, createEffect, ofType } from '@ngrx/effects';
import * as PrefActions from './preferences.actions';
import { PreferencesService } from '../../core/preferences.service';
import { mergeMap, map } from 'rxjs/operators';

@Injectable()
export class PreferencesEffects {
  constructor(private actions$: Actions, private preferencesService: PreferencesService) {}

  load$ = createEffect(() =>
    this.actions$.pipe(
      ofType(PrefActions.loadPreferences),
      mergeMap(() =>
        this.preferencesService.getMyPreferences().then(
          prefs => PrefActions.loadPreferencesSuccess({ prefs }),
          error => PrefActions.loadPreferencesFailure({ error })
        )
      )
    )
  );

  save$ = createEffect(() =>
    this.actions$.pipe(
      ofType(PrefActions.savePreferences),
      mergeMap(action =>
        this.preferencesService.saveMyPreferences(action.prefs).then(
          () => PrefActions.savePreferencesSuccess(),
          error => PrefActions.savePreferencesFailure({ error })
        )
      )
    )
  );

  reloadOnSave$ = createEffect(() =>
    this.actions$.pipe(
      ofType(PrefActions.savePreferencesSuccess),
      map(() => PrefActions.loadPreferences())
    )
  );
}
