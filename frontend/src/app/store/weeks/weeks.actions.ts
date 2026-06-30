import { createAction, props } from '@ngrx/store';
import { WeekEntry } from '../../core/week.service';

export const loadWeeks = createAction('[Weeks] Load');
export const loadWeeksSuccess = createAction('[Weeks] Load Success', props<{ weeks: WeekEntry[] }>());
export const loadWeeksFailure = createAction('[Weeks] Load Failure', props<{ error: any }>());

export const selectWeek = createAction('[Weeks] Select', props<{ weekStart: string }>());
