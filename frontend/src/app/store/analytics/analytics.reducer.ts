import { createReducer, on } from '@ngrx/store';
import * as AnalyticsActions from './analytics.actions';
import { DailyMetrics } from '../../shared/types';

export interface AnalyticsState {
  data: DailyMetrics[];
  loading: boolean;
  error?: any;
}

export const initialAnalyticsState: AnalyticsState = {
  data: [],
  loading: false
};

export const analyticsReducer = createReducer(
  initialAnalyticsState,
  on(AnalyticsActions.loadAnalytics, state => ({ ...state, loading: true })),
  on(AnalyticsActions.loadAnalyticsSuccess, (state, { data }) => ({ ...state, loading: false, data })),
  on(AnalyticsActions.loadAnalyticsFailure, (state, { error }) => ({ ...state, loading: false, error }))
);
