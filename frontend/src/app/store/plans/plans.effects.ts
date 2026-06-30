import { Injectable } from '@angular/core';
import { Actions, createEffect, ofType } from '@ngrx/effects';
import * as PlansActions from './plans.actions';
import { PlansService } from '../../core/plans.service';
import { map, mergeMap } from 'rxjs/operators';

@Injectable()
export class PlansEffects {
  constructor(private actions$: Actions, private plansService: PlansService) {}

  load$ = createEffect(() =>
    this.actions$.pipe(
      ofType(PlansActions.loadPlans),
      mergeMap(() =>
        this.plansService.getPlans().then(
          plans => PlansActions.loadPlansSuccess({ plans }),
          error => PlansActions.loadPlansFailure({ error })
        )
      )
    )
  );

  create$ = createEffect(() =>
    this.actions$.pipe(
      ofType(PlansActions.createPlan),
      mergeMap(action =>
        this.plansService.createPlan({ title: action.title, weekStart: action.weekStart }).then(
          () => PlansActions.createPlanSuccess(),
          error => PlansActions.createPlanFailure({ error })
        )
      )
    )
  );

  reloadOnCreate$ = createEffect(() =>
    this.actions$.pipe(
      ofType(PlansActions.createPlanSuccess),
      map(() => PlansActions.loadPlans())
    )
  );
}
