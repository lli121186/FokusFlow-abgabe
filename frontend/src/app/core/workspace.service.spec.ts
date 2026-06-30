import { TestBed } from '@angular/core/testing';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { provideHttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { WorkspaceService } from './workspace.service';
import { AuthService } from './auth.service';

describe('WorkspaceService', () => {
  let service: WorkspaceService;
  let mockAuthService: jasmine.SpyObj<AuthService>;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    mockAuthService = jasmine.createSpyObj<AuthService>('AuthService', [
      'getUserLabel',
    ]);
    mockAuthService.getUserLabel.and.returnValue('testuser');

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        WorkspaceService,
        { provide: AuthService, useValue: mockAuthService },
      ],
    });

    service = TestBed.inject(WorkspaceService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    localStorage.clear();
    httpMock.verify();
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  it('bootstrap should load fallback workspaces when localStorage is empty', async () => {
    await service.bootstrap();

    const workspaces = await firstValueFrom(service.workspaces$);
    expect(workspaces.length).toBe(2);
    expect(workspaces[0].kind).toBe('personal');
    expect(workspaces[1].kind).toBe('family');
  });

  it('bootstrap should restore workspaces from localStorage', async () => {
    const stored = [
      { id: 'ws-1', name: 'Saved Space', role: 'owner' as const, kind: 'team' as const },
    ];
    localStorage.setItem('ff_workspaces_v1', JSON.stringify(stored));

    await service.bootstrap();

    const workspaces = await firstValueFrom(service.workspaces$);
    expect(workspaces.length).toBe(1);
    expect(workspaces[0].name).toBe('Saved Space');
  });

  it('selectWorkspace should switch the current workspace', async () => {
    await service.bootstrap();

    const workspaces = await firstValueFrom(service.workspaces$);
    const second = workspaces[1];
    service.selectWorkspace(second.id);

    const current = await firstValueFrom(service.currentWorkspace$);
    expect(current?.id).toBe(second.id);
  });

  it('selectWorkspace with unknown id should not change current', async () => {
    await service.bootstrap();
    const before = await firstValueFrom(service.currentWorkspace$);

    service.selectWorkspace('nonexistent-id');

    const after = await firstValueFrom(service.currentWorkspace$);
    expect(after?.id).toBe(before?.id);
  });

  it('getCurrentWorkspaceId should return current workspace id', async () => {
    await service.bootstrap();
    const id = service.getCurrentWorkspaceId();
    expect(id).toBeTruthy();
    expect(typeof id).toBe('string');
  });

  it('createWorkspace should add and select new workspace', async () => {
    await service.bootstrap();
    const initialCount = (await firstValueFrom(service.workspaces$)).length;

    const created = await service.createWorkspace('Team Alpha', 'team');

    expect(created.name).toBe('Team Alpha');
    expect(created.kind).toBe('team');
    expect(created.role).toBe('owner');

    const workspaces = await firstValueFrom(service.workspaces$);
    expect(workspaces.length).toBe(initialCount + 1);

    const current = await firstValueFrom(service.currentWorkspace$);
    expect(current?.id).toBe(created.id);
  });

  it('createWorkspace with empty name should throw', async () => {
    await expectAsync(service.createWorkspace('  ', 'team')).toBeRejectedWithError('Name is required');
  });

  it('inviteByEmail should throw when no workspace is selected', async () => {
    await expectAsync(service.inviteByEmail('user@example.com')).toBeRejectedWithError(
      'No current workspace selected'
    );
  });

  it('inviteByEmail should throw for empty email list', async () => {
    await service.bootstrap();
    await expectAsync(service.inviteByEmail('')).toBeRejectedWithError('No valid emails provided');
  });

  it('inviteByEmail should handle backend unavailability gracefully', async () => {
    await service.bootstrap();

    const invitePromise = service.inviteByEmail('test@example.com');

    const req = httpMock.expectOne(r => r.url.includes('/invite'));
    req.error(new ProgressEvent('network error'));

    await expectAsync(invitePromise).toBeResolved();
  });

  it('inviteByEmail should parse comma-separated emails', async () => {
    await service.bootstrap();

    const invitePromise = service.inviteByEmail('a@test.com, b@test.com');

    const req = httpMock.expectOne(r => r.url.includes('/invite'));
    expect(req.request.body.emails).toEqual(['a@test.com', 'b@test.com']);
    req.flush({});

    await invitePromise;
  });

  it('workspaces$ should persist changes to localStorage', async () => {
    await service.bootstrap();
    await service.createWorkspace('Persist Test', 'team');

    const raw = localStorage.getItem('ff_workspaces_v1');
    expect(raw).toBeTruthy();
    const parsed = JSON.parse(raw!);
    expect(parsed.some((w: any) => w.name === 'Persist Test')).toBeTrue();
  });
});
