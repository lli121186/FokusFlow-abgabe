import { Injectable } from '@angular/core';
import { Actions, createEffect, ofType } from '@ngrx/effects';
import * as AnalyticsActions from './analytics.actions';
import { AnalyticsService } from '../../core/analytics.service';
import { mergeMap, map } from 'rxjs/operators';

@Injectable()
export class AnalyticsEffects {
  constructor(private actions$: Actions, private analyticsService: AnalyticsService) {}

  load$ = createEffect(() =>
    this.actions$.pipe(
      ofType(AnalyticsActions.loadAnalytics),
      mergeMap(action =>
        this.analyticsService.getOverview(action.from, action.to).then(
          data => AnalyticsActions.loadAnalyticsSuccess({ data }),
          error => AnalyticsActions.loadAnalyticsFailure({ error })
        )
      )
    )
  );
}
