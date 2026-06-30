import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { environment } from '../../environments/environment';
import { FocusBlock } from '../shared/types';

export interface CreateFocusBlockRequest {
  goal: string;
  startAt?: string;
  endAt?: string;
  color?: string;
  description?: string;
  checkupAt?: string;
}

export interface FocusStatusResponse {
  status: string;
}

@Injectable({ providedIn: 'root' })
export class FocusService {
  private http = inject(HttpClient);

  getBlocks(): Promise<FocusBlock[]> {
    return firstValueFrom(this.http.get<FocusBlock[]>(`${environment.apiUrl}/api/v1/focus-blocks`))
      .then(blocks => {
        try {
          (blocks || []).forEach(_b => {});
        } catch (error) {
          console.warn('blocks logging failed', error);
        }
        return blocks;
      });
  }

  createBlock(payload: CreateFocusBlockRequest): Promise<FocusBlock> {
    return firstValueFrom(this.http.post<FocusBlock>(`${environment.apiUrl}/api/v1/focus-blocks`, payload));
  }

  updateBlock(id: string, payload: Partial<CreateFocusBlockRequest>): Promise<FocusBlock> {
    return firstValueFrom(this.http.put<FocusBlock>(`${environment.apiUrl}/api/v1/focus-blocks/${id}`, payload));
  }

  deleteBlock(id: string): Promise<{ deleted: boolean }> {
    return firstValueFrom(this.http.delete<{ deleted: boolean }>(`${environment.apiUrl}/api/v1/focus-blocks/${id}`));
  }

  start(id: string): Promise<FocusStatusResponse> {
    return firstValueFrom(this.http.patch<FocusStatusResponse>(`${environment.apiUrl}/api/v1/focus-blocks/${id}/start`, {}));
  }

  finish(id: string): Promise<FocusStatusResponse> {
    return firstValueFrom(this.http.patch<FocusStatusResponse>(`${environment.apiUrl}/api/v1/focus-blocks/${id}/finish`, {}));
  }
}
