import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { environment } from '../../environments/environment';
import { DailyMetrics } from '../shared/types';

@Injectable({ providedIn: 'root' })
export class AnalyticsService {
  private http = inject(HttpClient);

  getOverview(from: string, to: string): Promise<DailyMetrics[]> {
    const url = `${environment.apiUrl}/analytics/api/v1/analytics/overview?from=${from}&to=${to}`;
    return firstValueFrom(this.http.get<DailyMetrics[]>(url));
  }
}
