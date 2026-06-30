import { Injectable } from '@angular/core';
import { Actions, createEffect, ofType } from '@ngrx/effects';
import * as RefActions from './reflections.actions';
import { ReflectionsService } from '../../core/reflections.service';
import { mergeMap, map, tap } from 'rxjs/operators';

@Injectable()
export class ReflectionsEffects {
  constructor(private actions$: Actions, private reflectionsService: ReflectionsService) {}

  load$ = createEffect(() =>
    this.actions$.pipe(
      ofType(RefActions.loadReflections),
      mergeMap(() =>
        this.reflectionsService.getReflections().then(
          reflections => RefActions.loadReflectionsSuccess({ reflections }),
          error => RefActions.loadReflectionsFailure({ error })
        )
      )
    )
  );

  create$ = createEffect(() =>
    this.actions$.pipe(
      ofType(RefActions.createReflection),
      mergeMap(action =>
        this.reflectionsService.createReflection({ 
          focusBlockId: action.focusBlockId, 
          goalId: action.goalId,
          score: action.score, 
          note: action.note 
        }).then(
          () => RefActions.createReflectionSuccess(),
          error => RefActions.createReflectionFailure({ error })
        )
      )
    )
  );

  reloadOnCreate$ = createEffect(() =>
    this.actions$.pipe(
      ofType(RefActions.createReflectionSuccess),
      map(() => RefActions.loadReflections())
    )
  );

  // Temporary diagnostic effect: log create failures to console so the developer
  // can inspect network/response details in the browser console while debugging.
  logCreateFailure$ = createEffect(
    () =>
      this.actions$.pipe(
        ofType(RefActions.createReflectionFailure),
        tap(({ error }) => console.error('[Reflections] create failed', error))
      ),
    { dispatch: false }
  );
}
