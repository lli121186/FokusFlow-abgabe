import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { environment } from '../../environments/environment';
import { Plan } from '../shared/types';

@Injectable({ providedIn: 'root' })
export class PlansService {
  private http = inject(HttpClient);

  getPlans(): Promise<Plan[]> {
    return firstValueFrom(this.http.get<Plan[]>(`${environment.apiUrl}/planner/api/v1/plans`));
  }

  createPlan(payload: { title: string; weekStart: string }) {
    return firstValueFrom(this.http.post(`${environment.apiUrl}/planner/api/v1/plans`, payload));
  }
}
