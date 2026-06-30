import { createReducer, on } from '@ngrx/store';
import * as RefActions from './reflections.actions';
import { Reflection } from '../../shared/types';

export interface ReflectionsState {
  reflections: Reflection[];
  loading: boolean;
  error?: any;
}

export const initialReflectionsState: ReflectionsState = {
  reflections: [],
  loading: false
};

export const reflectionsReducer = createReducer(
  initialReflectionsState,
  on(RefActions.loadReflections, state => ({ ...state, loading: true })),
  on(RefActions.loadReflectionsSuccess, (state, { reflections }) => ({ ...state, loading: false, reflections })),
  on(RefActions.loadReflectionsFailure, (state, { error }) => ({ ...state, loading: false, error })),
  on(RefActions.createReflection, state => ({ ...state, loading: true })),
  on(RefActions.createReflectionSuccess, state => ({ ...state, loading: false })),
  on(RefActions.createReflectionFailure, (state, { error }) => ({ ...state, loading: false, error }))
);
