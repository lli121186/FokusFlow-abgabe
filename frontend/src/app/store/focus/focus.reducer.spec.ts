import { focusReducer } from './focus.reducer';

describe('Focus Reducer', () => {
	it('should return the initial state', () => {
		const initialState = { blocks: [], loading: false };
		const result = focusReducer(undefined, {} as any);
		expect(result).toEqual(initialState);
	});
});
