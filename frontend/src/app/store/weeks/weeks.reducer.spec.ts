import { weeksReducer, initialState, WeeksState } from './weeks.reducer';
import { loadWeeksSuccess, loadWeeksFailure, selectWeek } from './weeks.actions';
import { WeekEntry } from '../../core/week.service';

describe('Weeks Reducer', () => {
  describe('unknown action', () => {
    it('should return the initial state', () => {
      const action = { type: 'UNKNOWN' } as any;
      const result = weeksReducer(initialState, action);

      expect(result).toBe(initialState);
    });
  });

  describe('loadWeeksSuccess', () => {
    it('should set weeks and set loading to false', () => {
      // Arrange
      const weeks: WeekEntry[] = [
        { title: 'Week 1', weekStart: '2025-01-01', displayDate: '01.01.2025' },
        { title: 'Week 2', weekStart: '2025-01-08', displayDate: '08.01.2025' }
      ];
      const action = loadWeeksSuccess({ weeks });

      // Act
      const result = weeksReducer(initialState, action);

      // Assert
      expect(result.weeks).toEqual(weeks);
      expect(result.loading).toBeFalse();
      expect(result.error).toBeFalsy();
    });

    it('should replace existing weeks', () => {
      // Arrange
      const oldWeeks: WeekEntry[] = [
        { title: 'Week 0', weekStart: '2024-12-01', displayDate: '01.12.2024' }
      ];
      const newWeeks: WeekEntry[] = [
        { title: 'Week 1', weekStart: '2025-01-01', displayDate: '01.01.2025' }
      ];
      const oldState: WeeksState = {
        ...initialState,
        weeks: oldWeeks
      };
      const action = loadWeeksSuccess({ weeks: newWeeks });

      // Act
      const result = weeksReducer(oldState, action);

      // Assert
      expect(result.weeks).toEqual(newWeeks);
      expect(result.weeks).not.toEqual(oldWeeks);
    });
  });

  describe('loadWeeksFailure', () => {
    it('should set error and set loading to false', () => {
      // Arrange
      const error = { message: 'Failed to load weeks' };
      const action = loadWeeksFailure({ error });

      // Act
      const result = weeksReducer(initialState, action);

      // Assert
      expect(result.error).toEqual(error);
      expect(result.loading).toBeFalse();
    });

    it('should preserve existing weeks on error', () => {
      // Arrange
      const weeks: WeekEntry[] = [
        { title: 'Week 1', weekStart: '2025-01-01', displayDate: '01.01.2025' }
      ];
      const oldState: WeeksState = {
        ...initialState,
        weeks
      };
      const error = { message: 'Network error' };
      const action = loadWeeksFailure({ error });

      // Act
      const result = weeksReducer(oldState, action);

      // Assert
      expect(result.weeks).toEqual(weeks);
      expect(result.error).toEqual(error);
    });
  });

  describe('selectWeek', () => {
    it('should set selected week start', () => {
      // Arrange
      const weekStart = '2025-01-15';
      const action = selectWeek({ weekStart });

      // Act
      const result = weeksReducer(initialState, action);

      // Assert
      expect(result.selectedWeekStart).toBe(weekStart);
    });

    it('should update selected week start', () => {
      // Arrange
      const oldState: WeeksState = {
        ...initialState,
        selectedWeekStart: '2025-01-01'
      };
      const newWeekStart = '2025-01-08';
      const action = selectWeek({ weekStart: newWeekStart });

      // Act
      const result = weeksReducer(oldState, action);

      // Assert
      expect(result.selectedWeekStart).toBe(newWeekStart);
    });
  });

  describe('initial state', () => {
    it('should have correct initial values', () => {
      expect(initialState.weeks).toEqual([]);
      expect(initialState.loading).toBeFalse();
      expect(initialState.error).toBeUndefined();
      expect(initialState.selectedWeekStart).toBeNull();
    });
  });
});
