import { createFeatureSelector, createSelector } from '@ngrx/store';
import { PreferencesState } from './preferences.reducer';

export const selectPreferencesState = createFeatureSelector<PreferencesState>('preferences');
export const selectMyPreferences = createSelector(selectPreferencesState, s => s?.prefs);
export const selectPreferencesLoading = createSelector(selectPreferencesState, s => s?.loading ?? false);
