import { createReducer, on } from '@ngrx/store';
import * as GoalsActions from './goals.actions';
import { DayGoal } from '../../core/goals.service';

export interface GoalsState {
  goals: DayGoal[];
  loading: boolean;
  error?: any;
}

export const initialState: GoalsState = {
  goals: [],
  loading: false
};

export const goalsReducer = createReducer(
  initialState,
  on(GoalsActions.loadGoals, state => ({ ...state, loading: true })),
  on(GoalsActions.loadGoalsSuccess, (state, { goals }) => ({ ...state, loading: false, goals })),
  on(GoalsActions.loadGoalsFailure, (state, { error }) => ({ ...state, loading: false, error })),

  on(GoalsActions.addGoal, state => ({ ...state, loading: true })),
  on(GoalsActions.addGoalSuccess, (state, { goal }) => ({
    ...state,
    loading: false,
    goals: [...state.goals, goal]
  })),
  on(GoalsActions.addGoalFailure, (state, { error }) => ({ ...state, loading: false, error })),

  on(GoalsActions.updateGoal, state => ({ ...state, loading: true })),
  on(GoalsActions.updateGoalSuccess, (state, { goal }) => ({
    ...state,
    loading: false,
    goals: state.goals.map(g => g.id === goal.id ? goal : g)
  })),
  on(GoalsActions.updateGoalFailure, (state, { error }) => ({ ...state, loading: false, error })),

  on(GoalsActions.removeGoal, state => ({ ...state, loading: true })),
  on(GoalsActions.removeGoalSuccess, (state, { id }) => ({
    ...state,
    loading: false,
    goals: state.goals.filter(g => g.id !== id)
  })),
  on(GoalsActions.removeGoalFailure, (state, { error }) => ({ ...state, loading: false, error }))
);
