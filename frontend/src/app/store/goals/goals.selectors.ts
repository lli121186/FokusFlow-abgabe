import { createFeatureSelector, createSelector } from '@ngrx/store';
import { GoalsState } from './goals.reducer';

export const selectGoalsState = createFeatureSelector<GoalsState>('goals');
export const selectAllGoals = createSelector(selectGoalsState, s => s?.goals ?? []);
export const selectGoalsLoading = createSelector(selectGoalsState, s => s?.loading ?? false);
