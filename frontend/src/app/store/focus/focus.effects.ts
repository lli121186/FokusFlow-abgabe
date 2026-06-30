import { Injectable } from '@angular/core';
import { Actions, createEffect, ofType } from '@ngrx/effects';
import * as FocusActions from './focus.actions';
import { map, mergeMap } from 'rxjs/operators';
import { FocusService } from '../../core/focus.service';

@Injectable()
export class FocusEffects {
  constructor(private actions$: Actions, private focusService: FocusService) {}

  load$ = createEffect(() =>
    this.actions$.pipe(
      ofType(FocusActions.loadFocus),
      mergeMap(() =>
        this.focusService.getBlocks().then(
          blocks => FocusActions.loadFocusSuccess({ blocks }),
          error => FocusActions.loadFocusFailure({ error })
        )
      )
    )
  );

  create$ = createEffect(() =>
    this.actions$.pipe(
      ofType(FocusActions.createFocus),
      mergeMap(action =>
        this.focusService.createBlock({ goal: action.goal, startAt: action.startAt, endAt: action.endAt, description: (action as any).description, checkupAt: (action as any).checkupAt, color: (action as any).color }).then(
          () => FocusActions.createFocusSuccess(),
          error => FocusActions.createFocusFailure({ error })
        )
      )
    )
  );

  update$ = createEffect(() =>
    this.actions$.pipe(
      ofType(FocusActions.updateFocus),
      mergeMap(action =>
        this.focusService.updateBlock((action as any).id, { goal: (action as any).goal, startAt: (action as any).startAt, endAt: (action as any).endAt, description: (action as any).description, checkupAt: (action as any).checkupAt, color: (action as any).color }).then(
          () => FocusActions.updateFocusSuccess(),
          error => FocusActions.updateFocusFailure({ error })
        )
      )
    )
  );

  delete$ = createEffect(() =>
    this.actions$.pipe(
      ofType(FocusActions.deleteFocus),
      mergeMap(action =>
        this.focusService.deleteBlock((action as any).id).then(
          () => FocusActions.deleteFocusSuccess(),
          error => FocusActions.deleteFocusFailure({ error })
        )
      )
    )
  );

  // after create success, reload blocks
  reloadOnCreate$ = createEffect(() =>
    this.actions$.pipe(
      ofType(FocusActions.createFocusSuccess),
      map(() => FocusActions.loadFocus())
    )
  );

  reloadOnUpdate$ = createEffect(() =>
    this.actions$.pipe(
      ofType(FocusActions.updateFocusSuccess),
      map(() => FocusActions.loadFocus())
    )
  );

  reloadOnDelete$ = createEffect(() =>
    this.actions$.pipe(
      ofType(FocusActions.deleteFocusSuccess),
      map(() => FocusActions.loadFocus())
    )
  );

  start$ = createEffect(() =>
    this.actions$.pipe(
      ofType(FocusActions.startFocus),
      mergeMap(action =>
        this.focusService.start(action.id).then(() => FocusActions.loadFocus(), error => FocusActions.loadFocusFailure({ error }))
      )
    )
  );

  finish$ = createEffect(() =>
    this.actions$.pipe(
      ofType(FocusActions.finishFocus),
      mergeMap(action =>
        this.focusService.finish(action.id).then(() => FocusActions.loadFocus(), error => FocusActions.loadFocusFailure({ error }))
      )
    )
  );
}
