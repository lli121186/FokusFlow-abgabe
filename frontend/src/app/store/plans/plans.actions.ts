import { createAction, props } from '@ngrx/store';
import { Plan } from '../../shared/types';

export const loadPlans = createAction('[Plans] Load');
export const loadPlansSuccess = createAction('[Plans] Load Success', props<{ plans: Plan[] }>());
export const loadPlansFailure = createAction('[Plans] Load Failure', props<{ error: any }>());

export const createPlan = createAction('[Plans] Create', props<{ title: string; weekStart: string }>());
export const createPlanSuccess = createAction('[Plans] Create Success');
export const createPlanFailure = createAction('[Plans] Create Failure', props<{ error: any }>());
