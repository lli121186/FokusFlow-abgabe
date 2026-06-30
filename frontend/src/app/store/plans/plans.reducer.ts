import { createReducer, on } from '@ngrx/store';
import * as PlansActions from './plans.actions';
import { Plan } from '../../shared/types';

export interface PlansState {
  plans: Plan[];
  loading: boolean;
  error?: any;
}

export const initialPlansState: PlansState = {
  plans: [],
  loading: false
};

export const plansReducer = createReducer(
  initialPlansState,
  on(PlansActions.loadPlans, state => ({ ...state, loading: true })),
  on(PlansActions.loadPlansSuccess, (state, { plans }) => ({ ...state, loading: false, plans })),
  on(PlansActions.loadPlansFailure, (state, { error }) => ({ ...state, loading: false, error })),
  on(PlansActions.createPlan, state => ({ ...state, loading: true })),
  on(PlansActions.createPlanSuccess, state => ({ ...state, loading: false })),
  on(PlansActions.createPlanFailure, (state, { error }) => ({ ...state, loading: false, error }))
);
