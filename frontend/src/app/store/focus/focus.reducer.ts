import { createReducer, on } from '@ngrx/store';
import * as FocusActions from './focus.actions';
import { FocusBlock } from '../../shared/types';

export interface FocusState {
  blocks: FocusBlock[];
  loading: boolean;
  error?: any;
}

export const initialState: FocusState = {
  blocks: [],
  loading: false,
};

export const focusReducer = createReducer(
  initialState,
  on(FocusActions.loadFocus, state => ({ ...state, loading: true })),
  on(FocusActions.loadFocusSuccess, (state, { blocks }) => ({ ...state, loading: false, blocks })),
  on(FocusActions.loadFocusFailure, (state, { error }) => ({ ...state, loading: false, error })),
  on(FocusActions.createFocus, state => ({ ...state, loading: true })),
  on(FocusActions.createFocusSuccess, state => ({ ...state, loading: false })),
  on(FocusActions.createFocusFailure, (state, { error }) => ({ ...state, loading: false, error }))
);
