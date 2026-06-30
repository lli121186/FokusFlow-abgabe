import { Injectable } from '@angular/core';
import { environment } from '../../environments/environment';
import { Subject, Observable } from 'rxjs';

export interface FocusEventData {
  type: string;
  eventId: string;
  at: string;
  userId: string;
  blockId: string;
  data: any;
}

/**
 * SSE service for real-time focus block updates.
 * Automatically handles connection, reconnection, and JWT authentication.
 */
@Injectable({ providedIn: 'root' })
export class FocusRealtimeService {
  private eventSource: EventSource | null = null;
  private reconnectAttempts = 0;
  private readonly maxReconnectAttempts = 3;
  private reconnectDelay = 5000; // Start with 5 seconds to avoid spamming the server
  private readonly maxReconnectDelay = 30000; // Max 30 seconds
  private lastConnectTs = 0;
  private readonly minConnectInterval = 15000; // Do not reconnect more than once per 15s
  
  // Event subjects for different event types
  private focusCreated$ = new Subject<FocusEventData>();
  private focusUpdated$ = new Subject<FocusEventData>();
  private focusDeleted$ = new Subject<FocusEventData>();
  private focusStarted$ = new Subject<FocusEventData>();
  private focusFinished$ = new Subject<FocusEventData>();
  private connected$ = new Subject<boolean>();
  
  constructor() {}
  
  /**
   * Connect to SSE stream with JWT authentication.
   * Call this after successful login.
   */
  connect(): void {
    if (this.eventSource) {
      return;
    }

    const now = Date.now();
    if (now - this.lastConnectTs < this.minConnectInterval) {
      console.warn('[SSE] Throttling connect attempt to avoid 429');
      return;
    }
    this.lastConnectTs = now;

    try {
      // Use withCredentials so the HttpOnly cookie is sent with the SSE connection
      const url = `${environment.apiUrl}/api/v1/focus-blocks/stream`;
      this.eventSource = new EventSource(url, { withCredentials: true });
      
      this.eventSource.onopen = () => {
        this.reconnectAttempts = 0;
        this.reconnectDelay = 1000;
        this.connected$.next(true);
      };
      
      this.eventSource.onerror = (error) => {
        console.error('[SSE] Connection error', error);
        this.connected$.next(false);
        this.handleReconnect();
      };
      
      // Listen for connection confirmation
      this.eventSource.addEventListener('connected', (event: any) => {
        const data = JSON.parse(event.data);
      });
      
      // Listen for focus block events
      this.eventSource.addEventListener('focus.created', (event: any) => {
        const data = JSON.parse(event.data);
        this.focusCreated$.next(data);
      });
      
      this.eventSource.addEventListener('focus.updated', (event: any) => {
        const data = JSON.parse(event.data);
        this.focusUpdated$.next(data);
      });
      
      this.eventSource.addEventListener('focus.deleted', (event: any) => {
        const data = JSON.parse(event.data);
        this.focusDeleted$.next(data);
      });
      
      this.eventSource.addEventListener('focus.started', (event: any) => {
        const data = JSON.parse(event.data);
        this.focusStarted$.next(data);
      });
      
      this.eventSource.addEventListener('focus.finished', (event: any) => {
        const data = JSON.parse(event.data);
        this.focusFinished$.next(data);
      });
      
    } catch (error) {
      console.error('[SSE] Failed to establish connection', error);
      this.handleReconnect();
    }
  }
  
  /**
   * Disconnect from SSE stream.
   * Call this on logout or component destroy.
   */
  disconnect(): void {
    if (this.eventSource) {
      this.eventSource.close();
      this.eventSource = null;
      this.reconnectAttempts = 0;
      this.connected$.next(false);
    }
  }
  
  /**
   * Handle reconnection with exponential backoff.
   */
  private handleReconnect(): void {
    this.disconnect();
    
    if (this.reconnectAttempts >= this.maxReconnectAttempts) {
      console.warn('[SSE] Max reconnect attempts reached. Stopping reconnection.');
      return;
    }
    
    this.reconnectAttempts++;
    setTimeout(() => {
      this.connect();
    }, this.reconnectDelay);
    
    // Exponential backoff
    this.reconnectDelay = Math.min(this.reconnectDelay * 2, this.maxReconnectDelay);
  }
  
  // Observables for components to subscribe to
  get onFocusCreated(): Observable<FocusEventData> {
    return this.focusCreated$.asObservable();
  }
  
  get onFocusUpdated(): Observable<FocusEventData> {
    return this.focusUpdated$.asObservable();
  }
  
  get onFocusDeleted(): Observable<FocusEventData> {
    return this.focusDeleted$.asObservable();
  }
  
  get onFocusStarted(): Observable<FocusEventData> {
    return this.focusStarted$.asObservable();
  }
  
  get onFocusFinished(): Observable<FocusEventData> {
    return this.focusFinished$.asObservable();
  }
  
  get onConnectionChange(): Observable<boolean> {
    return this.connected$.asObservable();
  }
}
