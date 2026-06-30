import { Injectable, inject } from '@angular/core';
import {
  HttpEvent,
  HttpHandler,
  HttpInterceptor,
  HttpRequest,
  HttpHandlerFn,
  HttpInterceptorFn
} from '@angular/common/http';
import { Observable } from 'rxjs';
import { WorkspaceService } from './workspace.service';

export const workspaceInterceptor: HttpInterceptorFn = (req, next: HttpHandlerFn) => {
  const workspace = inject(WorkspaceService);
  const workspaceId = workspace.getCurrentWorkspaceId();
  
  // Add X-Workspace-Id header if we have a workspace
  if (workspaceId) {
    req = req.clone({
      setHeaders: {
        'X-Workspace-Id': workspaceId
      }
    });
  }

  return next(req);
};

