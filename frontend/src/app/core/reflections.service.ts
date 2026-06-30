import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { firstValueFrom, map } from 'rxjs';
import { environment } from '../../environments/environment';
import { Reflection } from '../shared/types';
import { WorkspaceService } from './workspace.service';

@Injectable({ providedIn: 'root' })
export class ReflectionsService {
  private http = inject(HttpClient);
  private workspace = inject(WorkspaceService);

  private buildParams(): { params?: HttpParams } {
    const ws = this.workspace.getCurrentWorkspaceId();
    if (!ws) return {};
    return { params: new HttpParams().set('workspaceId', ws) };
  }

  getReflections(): Promise<Reflection[]> {
    const url = `${environment.apiUrl}/reflection/api/v1/reflections`;
    const ws = this.workspace.getCurrentWorkspaceId();
    return firstValueFrom(
      this.http.get<Reflection[]>(url, this.buildParams()).pipe(
        map(refs => {
          if (!ws) return refs;
          // Keep entries without workspaceId (legacy) or matching the current workspace; drop only other workspaces.
          return (refs || []).filter(r => !r.workspaceId || r.workspaceId === ws);
        })
      )
    );
  }

  createReflection(payload: { focusBlockId?: string; goalId?: string; score: number; note: string }) {
    const url = `${environment.apiUrl}/reflection/api/v1/reflections`;
    const ws = this.workspace.getCurrentWorkspaceId();
    const body = ws ? { ...payload, workspaceId: ws } : payload;
    return firstValueFrom(this.http.post(url, body, this.buildParams()));
  }
}
