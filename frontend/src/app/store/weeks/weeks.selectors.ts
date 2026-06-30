import { createFeatureSelector, createSelector } from '@ngrx/store';
import { WeeksState } from './weeks.reducer';

export const weeksFeatureKey = 'weeks';

export const selectWeeksState = createFeatureSelector<WeeksState>(weeksFeatureKey);

export const selectAllWeeks = createSelector(selectWeeksState, (s) => s.weeks);
export const selectWeeksLoading = createSelector(selectWeeksState, (s) => s.loading);
export const selectSelectedWeek = createSelector(selectWeeksState, (s) => s.selectedWeekStart);
