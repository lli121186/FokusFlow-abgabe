import { createFeatureSelector, createSelector } from '@ngrx/store';
import { ReflectionsState } from './reflections.reducer';

export const selectReflectionsState = createFeatureSelector<ReflectionsState>('reflections');
export const selectAllReflections = createSelector(selectReflectionsState, s => s?.reflections ?? []);
export const selectReflectionsLoading = createSelector(selectReflectionsState, s => s?.loading ?? false);
