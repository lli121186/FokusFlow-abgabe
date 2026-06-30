import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { BehaviorSubject, firstValueFrom } from 'rxjs';
import { environment } from '../../environments/environment';
import { AuthService } from './auth.service';

export type WorkspaceRole = 'owner' | 'editor' | 'viewer';
export type WorkspaceKind = 'personal' | 'family' | 'team';

export interface Workspace {
  id: string;
  name: string;
  role: WorkspaceRole;
  kind: WorkspaceKind;
  description?: string;
}

@Injectable({ providedIn: 'root' })
export class WorkspaceService {
  private http = inject(HttpClient);
  private auth = inject(AuthService);
  private storageKey = 'ff_workspace_id';
  private listStorageKey = 'ff_workspaces_v1';

  private workspacesSubject = new BehaviorSubject<Workspace[]>([]);
  private currentWorkspaceSubject = new BehaviorSubject<Workspace | null>(null);
  private creating = false;

  workspaces$ = this.workspacesSubject.asObservable();
  currentWorkspace$ = this.currentWorkspaceSubject.asObservable();

  /**
   * Bootstraps the workspace list from backend; falls back to a local personal/family pair
   * so the UI can render even before the API exists.
   */
  async bootstrap(): Promise<void> {
    const stored = this.loadWorkspaces();
    const list = stored.length ? stored : this.buildFallback();
    // Backend endpoint for workspaces is not available yet; use local list
    this.workspacesSubject.next(list);
    this.ensureCurrent(list);
  }

  selectWorkspace(id: string): void {
    const found = this.workspacesSubject.value.find(w => w.id === id);
    if (found) {
      this.currentWorkspaceSubject.next(found);
      localStorage.setItem(this.storageKey, found.id);
    }
  }

  async createWorkspace(name: string, kind: WorkspaceKind): Promise<Workspace> {
    const trimmed = name.trim();
    if (!trimmed) throw new Error('Name is required');
    if (this.creating) throw new Error('Already creating');
    this.creating = true;
    try {
      // No backend endpoint yet; create locally
      const local: Workspace = {
        id: `${kind}:${trimmed.toLowerCase()}`,
        name: trimmed,
        role: 'owner',
        kind,
      };
      this.appendAndSelect(local);
      this.persistWorkspaces();
      return local;
    } finally {
      this.creating = false;
    }
  }

  /**
   * Invite one or more users by email to the current workspace.
   * If backend is unavailable, performs a local no-op and resolves.
   */
  async inviteByEmail(emails: string | string[]): Promise<void> {
    const wsId = this.getCurrentWorkspaceId();
    if (!wsId) throw new Error('No current workspace selected');
    const list = Array.isArray(emails)
      ? emails
      : (emails || '').split(/[,;\s]+/).map(e => e.trim()).filter(Boolean);
    if (!list.length) throw new Error('No valid emails provided');

    const payload = { emails: list } as any;
    const url = `${environment.apiUrl}/workspace/api/v1/workspaces/${encodeURIComponent(wsId)}/invite`;
    try {
      await firstValueFrom(this.http.post(url, payload));
    } catch (error) {
      console.warn('[WorkspaceService] invite endpoint unavailable, falling back to local no-op', error);
      // Fallback: simulate success so UI can proceed
    }
  }

  getCurrentWorkspaceId(): string | null {
    return this.currentWorkspaceSubject.value?.id ?? null;
  }

  private ensureCurrent(list: Workspace[]): void {
    const stored = localStorage.getItem(this.storageKey);
    const found = list.find(w => w.id === stored) ?? list[0] ?? null;
    if (found) {
      this.currentWorkspaceSubject.next(found);
      localStorage.setItem(this.storageKey, found.id);
    } else {
      this.currentWorkspaceSubject.next(null);
    }
  }

  private appendAndSelect(workspace: Workspace): void {
    const list = this.workspacesSubject.value;
    const exists = list.find(w => w.id === workspace.id);
    const next = exists ? list : [...list, workspace];
    this.workspacesSubject.next(next);
    this.selectWorkspace(workspace.id);
    this.persistWorkspaces();
  }

  private buildFallback(): Workspace[] {
    const userLabel = this.auth.getUserLabel() || 'Personal';
    return [
      { id: 'personal', name: `${userLabel} (Personal)`, role: 'owner', kind: 'personal' },
      { id: 'family', name: 'Family Space', role: 'owner', kind: 'family' }
    ];
  }

  private persistWorkspaces(): void {
    try {
      const list = this.workspacesSubject.value;
      localStorage.setItem(this.listStorageKey, JSON.stringify(list));
    } catch (error) {
      console.warn('[WorkspaceService] persistWorkspaces failed', error);
    }
  }

  private loadWorkspaces(): Workspace[] {
    try {
      const raw = localStorage.getItem(this.listStorageKey);
      if (!raw) return [];
      const parsed = JSON.parse(raw) as Workspace[];
      return Array.isArray(parsed) ? parsed : [];
    } catch (error) {
      console.warn('[WorkspaceService] loadWorkspaces failed', error);
      return [];
    }
  }
}
