import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { environment } from '../../environments/environment';
import { Preferences } from '../shared/types';

@Injectable({ providedIn: 'root' })
export class PreferencesService {
  private http = inject(HttpClient);

  getMyPreferences(): Promise<Preferences> {
    return firstValueFrom(this.http.get<Preferences>(`${environment.apiUrl}/api/v1/preferences/me`));
  }

  saveMyPreferences(payload: any) {
    return firstValueFrom(this.http.put(`${environment.apiUrl}/api/v1/preferences/me`, payload));
  }
}
