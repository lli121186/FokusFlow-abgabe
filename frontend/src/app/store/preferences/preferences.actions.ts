import { createAction, props } from '@ngrx/store';
import { Preferences } from '../../shared/types';

export const loadPreferences = createAction('[Preferences] Load');
export const loadPreferencesSuccess = createAction('[Preferences] Load Success', props<{ prefs: Preferences }>());
export const loadPreferencesFailure = createAction('[Preferences] Load Failure', props<{ error: any }>());

export const savePreferences = createAction('[Preferences] Save', props<{ prefs: any }>());
export const savePreferencesSuccess = createAction('[Preferences] Save Success');
export const savePreferencesFailure = createAction('[Preferences] Save Failure', props<{ error: any }>());
