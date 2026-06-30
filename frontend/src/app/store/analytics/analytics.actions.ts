import { createAction, props } from '@ngrx/store';
import { DailyMetrics } from '../../shared/types';

export const loadAnalytics = createAction('[Analytics] Load', props<{ from: string; to: string }>());
export const loadAnalyticsSuccess = createAction('[Analytics] Load Success', props<{ data: DailyMetrics[] }>());
export const loadAnalyticsFailure = createAction('[Analytics] Load Failure', props<{ error: any }>());
