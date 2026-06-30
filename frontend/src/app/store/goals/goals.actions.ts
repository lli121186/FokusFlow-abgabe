import { createAction, props } from '@ngrx/store';
import { DayGoal } from '../../core/goals.service';

export const loadGoals = createAction('[Goals] Load', props<{ date?: string }>());
export const loadGoalsSuccess = createAction('[Goals] Load Success', props<{ goals: DayGoal[] }>());
export const loadGoalsFailure = createAction('[Goals] Load Failure', props<{ error: any }>());

export const addGoal = createAction('[Goals] Add', props<{ goal: Omit<DayGoal, 'id'> }>());
export const addGoalSuccess = createAction('[Goals] Add Success', props<{ goal: DayGoal }>());
export const addGoalFailure = createAction('[Goals] Add Failure', props<{ error: any }>());

export const updateGoal = createAction('[Goals] Update', props<{ id: string; changes: Partial<Omit<DayGoal, 'id'>> }>());
export const updateGoalSuccess = createAction('[Goals] Update Success', props<{ goal: DayGoal }>());
export const updateGoalFailure = createAction('[Goals] Update Failure', props<{ error: any }>());

export const removeGoal = createAction('[Goals] Remove', props<{ id: string }>());
export const removeGoalSuccess = createAction('[Goals] Remove Success', props<{ id: string }>());
export const removeGoalFailure = createAction('[Goals] Remove Failure', props<{ error: any }>());
