import { Injectable } from '@angular/core';
import { Actions, createEffect, ofType } from '@ngrx/effects';
import * as GoalsActions from './goals.actions';
import { mergeMap, map, catchError } from 'rxjs/operators';
import { of } from 'rxjs';
import { GoalsService } from '../../core/goals.service';

@Injectable()
export class GoalsEffects {
  constructor(private actions$: Actions, private goalsService: GoalsService) {}

  /** Load goals for a given date (defaults to today). */
  load$ = createEffect(() =>
    this.actions$.pipe(
      ofType(GoalsActions.loadGoals),
      mergeMap(action => {
        const date = action.date ?? todayIso();
        return this.goalsService.loadForDate(date).pipe(
          map(goals => GoalsActions.loadGoalsSuccess({ goals })),
          catchError(err => of(GoalsActions.loadGoalsFailure({ error: err })))
        );
      })
    )
  );

  /** Create a goal via the API. */
  add$ = createEffect(() =>
    this.actions$.pipe(
      ofType(GoalsActions.addGoal),
      mergeMap(action => {
        const { title, date, completed, score, workspaceId } = action.goal as any;
        return this.goalsService.add({ title, date, completed, score, workspaceId }).pipe(
          map(goal => GoalsActions.addGoalSuccess({ goal })),
          catchError(err => of(GoalsActions.addGoalFailure({ error: err })))
        );
      })
    )
  );

  /** Update a goal via the API. */
  update$ = createEffect(() =>
    this.actions$.pipe(
      ofType(GoalsActions.updateGoal),
      mergeMap(action =>
        this.goalsService.update(action.id, action.changes as any).pipe(
          map(goal => GoalsActions.updateGoalSuccess({ goal })),
          catchError(err => of(GoalsActions.updateGoalFailure({ error: err })))
        )
      )
    )
  );

  /** Remove a goal via the API. */
  remove$ = createEffect(() =>
    this.actions$.pipe(
      ofType(GoalsActions.removeGoal),
      mergeMap(action =>
        this.goalsService.remove(action.id).pipe(
          map(() => GoalsActions.removeGoalSuccess({ id: action.id })),
          catchError(err => of(GoalsActions.removeGoalFailure({ error: err })))
        )
      )
    )
  );
}

/** Returns today's date as yyyy-mm-dd in local time. */
function todayIso(): string {
  const now = new Date();
  const yyyy = now.getFullYear();
  const mm = String(now.getMonth() + 1).padStart(2, '0');
  const dd = String(now.getDate()).padStart(2, '0');
  return `${yyyy}-${mm}-${dd}`;
}
