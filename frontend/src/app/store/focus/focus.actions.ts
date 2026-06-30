import { createAction, props } from '@ngrx/store';
import { FocusBlock } from '../../shared/types';

export const loadFocus = createAction('[Focus] Load Focus Blocks');
export const loadFocusSuccess = createAction('[Focus] Load Success', props<{ blocks: FocusBlock[] }>());
export const loadFocusFailure = createAction('[Focus] Load Failure', props<{ error: any }>());

export const createFocus = createAction('[Focus] Create', props<{ goal: string; startAt: string; endAt: string; description?: string; checkupAt?: string; goals?: string | string[]; color?: string; linkedTo?: string }>());
export const createFocusSuccess = createAction('[Focus] Create Success');
export const createFocusFailure = createAction('[Focus] Create Failure', props<{ error: any }>());

export const updateFocus = createAction('[Focus] Update', props<{ id: string; goal?: string; startAt?: string; endAt?: string; description?: string; checkupAt?: string; goals?: string | string[]; color?: string }>());
export const updateFocusSuccess = createAction('[Focus] Update Success');
export const updateFocusFailure = createAction('[Focus] Update Failure', props<{ error: any }>());

export const deleteFocus = createAction('[Focus] Delete', props<{ id: string }>());
export const deleteFocusSuccess = createAction('[Focus] Delete Success');
export const deleteFocusFailure = createAction('[Focus] Delete Failure', props<{ error: any }>());

export const startFocus = createAction('[Focus] Start', props<{ id: string }>());
export const finishFocus = createAction('[Focus] Finish', props<{ id: string }>());
