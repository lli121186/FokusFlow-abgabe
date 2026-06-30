import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { BehaviorSubject, Observable, of } from 'rxjs';
import { catchError, tap } from 'rxjs/operators';

export interface DayGoal {
  id: string;
  userId?: string;
  workspaceId?: string;
  title: string;
  completed?: boolean;
  score?: number; // 1..10
  goalDate?: string; // yyyy-mm-dd (server field)
  createdAt?: string;
  // Legacy / local-compat fields kept for backward compatibility with components
  date?: string; // yyyy-mm-dd (used by focus.component filter)
  startAt?: string; // ISO
  endAt?: string; // ISO
  attachedToFocusId?: string | null;
  description?: string;
}

export interface CreateGoalRequest {
  title: string;
  date?: string;
  completed?: boolean;
  score?: number;
  workspaceId?: string;
}

@Injectable({ providedIn: 'root' })
export class GoalsService {
  private readonly apiBase = '/api/v1/goals';

  private goalsSubject = new BehaviorSubject<DayGoal[]>([]);
  /** Reactive goals list — components/effects can subscribe to this. */
  goals$ = this.goalsSubject.asObservable();

  constructor(private http: HttpClient) {}

  /**
   * Load goals for a specific date from the API.
   * Updates the internal BehaviorSubject cache on success.
   */
  loadForDate(date: string): Observable<DayGoal[]> {
    return this.http.get<DayGoal[]>(`${this.apiBase}/daily`, { params: { date } }).pipe(
      tap(goals => {
        // Normalise: map goalDate → date so existing components that filter on `g.date` keep working
        const normalised = goals.map(g => ({
          ...g,
          date: g.date ?? g.goalDate,
        }));
        this.goalsSubject.next(normalised);
      }),
      catchError(err => {
        console.error('Failed to load goals', err);
        return of([]);
      })
    );
  }

  /** Synchronous read of the current in-memory cache. */
  getAll(): DayGoal[] {
    return this.goalsSubject.getValue();
  }

  /** Filter the in-memory cache by date (checks both `date` and `goalDate`). */
  getForDate(date: string): DayGoal[] {
    return this.goalsSubject.getValue().filter(
      g => (g.date === date || g.goalDate === date) && !g.attachedToFocusId
    );
  }

  /** Filter the in-memory cache by attached focus block id. */
  getForFocus(focusId: string): DayGoal[] {
    return this.goalsSubject.getValue().filter(g => g.attachedToFocusId === focusId);
  }

  /**
   * Create a new goal via API.
   * Returns Observable<DayGoal> — callers (effects) must subscribe / pipe.
   */
  add(goal: CreateGoalRequest): Observable<DayGoal> {
    const body: Record<string, any> = {
      title: goal.title,
      completed: goal.completed ?? false,
      score: goal.score ?? null,
      date: goal.date ?? null,
    };
    if (goal.workspaceId) body['workspaceId'] = goal.workspaceId;

    return this.http.post<DayGoal>(`${this.apiBase}`, body).pipe(
      tap(created => {
        const normalised = { ...created, date: created.date ?? created.goalDate };
        const current = this.goalsSubject.getValue();
        this.goalsSubject.next([...current, normalised]);
      }),
      catchError(err => {
        console.error('Failed to create goal', err);
        throw err;
      })
    );
  }

  /**
   * Update an existing goal via API.
   * Returns Observable<DayGoal> — callers (effects) must subscribe / pipe.
   */
  update(id: string, changes: Partial<Omit<DayGoal, 'id'>>): Observable<DayGoal> {
    return this.http.put<DayGoal>(`${this.apiBase}/${id}`, changes).pipe(
      tap(updated => {
        const normalised = { ...updated, date: updated.date ?? updated.goalDate };
        const current = this.goalsSubject.getValue();
        this.goalsSubject.next(current.map(g => g.id === id ? normalised : g));
      }),
      catchError(err => {
        console.error('Failed to update goal', err);
        throw err;
      })
    );
  }

  /**
   * Delete a goal via API.
   * Returns Observable<void> — callers (effects) must subscribe / pipe.
   */
  remove(id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiBase}/${id}`).pipe(
      tap(() => {
        const current = this.goalsSubject.getValue();
        this.goalsSubject.next(current.filter(g => g.id !== id));
      }),
      catchError(err => {
        console.error('Failed to delete goal', err);
        throw err;
      })
    );
  }

  /** Clear the in-memory cache (e.g. on logout). */
  clear(): void {
    this.goalsSubject.next([]);
  }
}
