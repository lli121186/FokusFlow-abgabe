import { createFeatureSelector, createSelector } from '@ngrx/store';
import { AnalyticsState } from './analytics.reducer';

export const selectAnalyticsState = createFeatureSelector<AnalyticsState>('analytics');
export const selectAnalyticsData = createSelector(selectAnalyticsState, s => s?.data ?? []);
export const selectAnalyticsLoading = createSelector(selectAnalyticsState, s => s?.loading ?? false);
