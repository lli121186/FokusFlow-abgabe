import { createFeatureSelector, createSelector } from '@ngrx/store';
import { FocusState } from './focus.reducer';

export const selectFocusState = createFeatureSelector<FocusState>('focus');

export const selectFocusBlocks = createSelector(selectFocusState, s => s?.blocks ?? []);
export const selectFocusLoading = createSelector(selectFocusState, s => s?.loading ?? false);
