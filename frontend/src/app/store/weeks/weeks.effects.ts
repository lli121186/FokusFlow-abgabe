import { Injectable } from '@angular/core';
import { Actions, createEffect, ofType } from '@ngrx/effects';
import * as WeeksActions from './weeks.actions';
import { WeekService } from '../../core/week.service';
import { catchError, map, mergeMap, of } from 'rxjs';

@Injectable()
export class WeeksEffects {
  load$ = createEffect(() =>
    this.actions$.pipe(
      ofType(WeeksActions.loadWeeks),
      mergeMap(() => this.weekService.getWeeks(1).then(w => WeeksActions.loadWeeksSuccess({ weeks: w })).catch(e => WeeksActions.loadWeeksFailure({ error: e })))
    )
  );

  constructor(private actions$: Actions, private weekService: WeekService) {}
}
