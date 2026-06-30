import { createFeatureSelector, createSelector } from '@ngrx/store';
import { PlansState } from './plans.reducer';

export const selectPlansState = createFeatureSelector<PlansState>('plans');

export const selectAllPlans = createSelector(selectPlansState, s => s?.plans ?? []);
export const selectPlansLoading = createSelector(selectPlansState, s => s?.loading ?? false);
