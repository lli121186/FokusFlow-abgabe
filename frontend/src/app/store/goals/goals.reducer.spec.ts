import { goalsReducer } from './goals.reducer';

describe('Goals Reducer', () => {
	it('should return the initial state', () => {
		const initialState = { goals: [], loading: false };
		expect(goalsReducer(undefined, {} as any)).toEqual(initialState);
	});

	it('should return unchanged state for unknown action', () => {
		const previousState = { goals: [], loading: false };
		const action = { type: 'UNKNOWN_ACTION', payload: { id: 1, name: 'Test Goal' } };
		const expectedState = { goals: [], loading: false };
		expect(goalsReducer(previousState as any, action as any)).toEqual(expectedState);
	});
});
