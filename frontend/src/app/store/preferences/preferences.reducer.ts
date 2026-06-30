import { createReducer, on } from '@ngrx/store';
import * as PrefActions from './preferences.actions';
import { Preferences } from '../../shared/types';

export interface PreferencesState {
  prefs?: Preferences;
  loading: boolean;
  error?: any;
}

export const initialPreferencesState: PreferencesState = {
  prefs: undefined,
  loading: false
};

export const preferencesReducer = createReducer(
  initialPreferencesState,
  on(PrefActions.loadPreferences, state => ({ ...state, loading: true })),
  on(PrefActions.loadPreferencesSuccess, (state, { prefs }) => ({ ...state, loading: false, prefs })),
  on(PrefActions.loadPreferencesFailure, (state, { error }) => ({ ...state, loading: false, error })),
  on(PrefActions.savePreferences, state => ({ ...state, loading: true })),
  on(PrefActions.savePreferencesSuccess, state => ({ ...state, loading: false })),
  on(PrefActions.savePreferencesFailure, (state, { error }) => ({ ...state, loading: false, error }))
);
