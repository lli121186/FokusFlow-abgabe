import { createReducer, on } from '@ngrx/store';
import * as WeeksActions from './weeks.actions';
import { WeekEntry } from '../../core/week.service';

export interface WeeksState {
  weeks: WeekEntry[];
  selectedWeekStart: string | null;
  loading: boolean;
  error?: any;
}

export const initialState: WeeksState = {
  weeks: [],
  selectedWeekStart: null,
  loading: false
};

export const weeksReducer = createReducer(
  initialState,
  on(WeeksActions.loadWeeks, (s) => ({ ...s, loading: true })),
  on(WeeksActions.loadWeeksSuccess, (s, { weeks }) => ({ ...s, loading: false, weeks, selectedWeekStart: s.selectedWeekStart ?? (weeks[0]?.weekStart ?? null) })),
  on(WeeksActions.loadWeeksFailure, (s, { error }) => ({ ...s, loading: false, error })),
  on(WeeksActions.selectWeek, (s, { weekStart }) => ({ ...s, selectedWeekStart: weekStart }))
);
