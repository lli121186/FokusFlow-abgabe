import { createAction, props } from '@ngrx/store';
import { Reflection } from '../../shared/types';

export const loadReflections = createAction('[Reflections] Load');
export const loadReflectionsSuccess = createAction('[Reflections] Load Success', props<{ reflections: Reflection[] }>());
export const loadReflectionsFailure = createAction('[Reflections] Load Failure', props<{ error: any }>());

export const createReflection = createAction('[Reflections] Create', props<{ focusBlockId?: string; goalId?: string; score: number; note: string }>());
export const createReflectionSuccess = createAction('[Reflections] Create Success');
export const createReflectionFailure = createAction('[Reflections] Create Failure', props<{ error: any }>());
