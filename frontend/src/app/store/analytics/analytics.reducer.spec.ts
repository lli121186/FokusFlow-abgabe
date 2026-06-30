import { analyticsReducer } from './analytics.reducer';

describe('Analytics Reducer', () => {
    it('should return the initial state', () => {
        const initialState = { data: [], loading: false };
        const result = analyticsReducer(undefined, {} as any);
        expect(result).toEqual(initialState);
    });

    it('should handle an action', () => {
        const initialState = { data: [], loading: false };
        const action = { type: 'ACTION_TYPE' };
        const expectedState = { data: [], loading: false };
        const result = analyticsReducer(initialState as any, action as any);
        expect(result).toEqual(expectedState);
    });
});
