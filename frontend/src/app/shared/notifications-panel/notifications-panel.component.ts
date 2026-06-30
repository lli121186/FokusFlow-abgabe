import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { NotificationsService, Notification } from '../../core/notifications.service';
import { Observable } from 'rxjs';

@Component({
  selector: 'app-notifications-panel',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="notifications-panel" *ngIf="showPanel">
      <div class="notifications-header">
        <h3>🔔 Benachrichtigungen</h3>
        <div class="notifications-actions">
          <button class="icon-btn" (click)="markAllAsRead()" [disabled]="(unreadCount$ | async) === 0" title="Alle als gelesen markieren">
            ✓
          </button>
          <button class="icon-btn" (click)="closePanel()" title="Schließen">
            ✕
          </button>
        </div>
      </div>
      <div class="notifications-list">
        <div *ngIf="(notifications$ | async)?.length === 0" class="no-notifications">
          Keine Benachrichtigungen
        </div>
        <div 
          *ngFor="let notification of (notifications$ | async)" 
          class="notification-item"
          [class.unread]="!notification.read"
          [class.info]="notification.type === 'info'"
          [class.success]="notification.type === 'success'"
          [class.warning]="notification.type === 'warning'"
          [class.error]="notification.type === 'error'"
          (click)="markAsRead(notification.id)">
          <div class="notification-header">
            <span class="notification-icon">{{ getIcon(notification.type) }}</span>
            <strong>{{ notification.title }}</strong>
            <button class="icon-btn-small" (click)="deleteNotification($event, notification.id)">✕</button>
          </div>
          <div class="notification-message">{{ notification.message }}</div>
          <div class="notification-time">{{ formatTime(notification.timestamp) }}</div>
        </div>
      </div>
    </div>
    <div class="notifications-overlay" *ngIf="showPanel" (click)="closePanel()"></div>
  `,
  styles: [`
    .notifications-panel {
      position: fixed;
      top: 60px;
      right: 20px;
      width: 380px;
      max-height: 600px;
      background: white;
      border-radius: 12px;
      box-shadow: 0 10px 40px rgba(0,0,0,0.15);
      z-index: 1000;
      display: flex;
      flex-direction: column;
    }
    .notifications-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding: 1rem;
      border-bottom: 1px solid #e5e7eb;
    }
    .notifications-header h3 {
      margin: 0;
      font-size: 1.1rem;
    }
    .notifications-actions {
      display: flex;
      gap: 0.5rem;
    }
    .notifications-list {
      overflow-y: auto;
      max-height: 500px;
      padding: 0.5rem;
    }
    .no-notifications {
      text-align: center;
      padding: 2rem;
      color: #6b7280;
    }
    .notification-item {
      padding: 0.75rem;
      margin-bottom: 0.5rem;
      border-radius: 8px;
      cursor: pointer;
      transition: background-color 0.2s;
      border-left: 4px solid transparent;
    }
    .notification-item:hover {
      background-color: #f9fafb;
    }
    .notification-item.unread {
      background-color: #eff6ff;
    }
    .notification-item.info { border-left-color: #3b82f6; }
    .notification-item.success { border-left-color: #10b981; }
    .notification-item.warning { border-left-color: #f59e0b; }
    .notification-item.error { border-left-color: #ef4444; }
    .notification-header {
      display: flex;
      align-items: center;
      gap: 0.5rem;
      margin-bottom: 0.25rem;
    }
    .notification-icon {
      font-size: 1.2rem;
    }
    .notification-message {
      font-size: 0.875rem;
      color: #374151;
      margin-bottom: 0.25rem;
    }
    .notification-time {
      font-size: 0.75rem;
      color: #9ca3af;
    }
    .icon-btn {
      background: none;
      border: 1px solid #e5e7eb;
      border-radius: 6px;
      padding: 0.25rem 0.5rem;
      cursor: pointer;
      font-size: 0.875rem;
      transition: all 0.2s;
    }
    .icon-btn:hover:not(:disabled) {
      background-color: #f3f4f6;
    }
    .icon-btn:disabled {
      opacity: 0.5;
      cursor: not-allowed;
    }
    .icon-btn-small {
      background: none;
      border: none;
      cursor: pointer;
      color: #9ca3af;
      margin-left: auto;
      padding: 0.25rem;
    }
    .icon-btn-small:hover {
      color: #374151;
    }
    .notifications-overlay {
      position: fixed;
      top: 0;
      left: 0;
      right: 0;
      bottom: 0;
      background: rgba(0,0,0,0.2);
      z-index: 999;
    }
  `]
})
export class NotificationsPanelComponent implements OnInit {
  private notificationsService = inject(NotificationsService);
  
  notifications$!: Observable<Notification[]>;
  unreadCount$!: Observable<number>;
  showPanel = false;

  ngOnInit(): void {
    this.notifications$ = this.notificationsService.notifications$;
    this.unreadCount$ = this.notificationsService.unreadCount$;
  }

  togglePanel(): void {
    this.showPanel = !this.showPanel;
  }

  closePanel(): void {
    this.showPanel = false;
  }

  markAsRead(id: string): void {
    this.notificationsService.markAsRead(id);
  }

  markAllAsRead(): void {
    this.notificationsService.markAllAsRead();
  }

  deleteNotification(event: Event, id: string): void {
    event.stopPropagation();
    this.notificationsService.deleteNotification(id);
  }

  getIcon(type: string): string {
    const icons: Record<string, string> = {
      info: 'ℹ️',
      success: '✅',
      warning: '⚠️',
      error: '❌'
    };
    return icons[type] || 'ℹ️';
  }

  formatTime(timestamp: string): string {
    const date = new Date(timestamp);
    const now = new Date();
    const diff = now.getTime() - date.getTime();
    const minutes = Math.floor(diff / 60000);
    const hours = Math.floor(minutes / 60);
    const days = Math.floor(hours / 24);

    if (minutes < 1) return 'Gerade eben';
    if (minutes < 60) return `vor ${minutes} Min`;
    if (hours < 24) return `vor ${hours} Std`;
    if (days < 7) return `vor ${days} Tag${days > 1 ? 'en' : ''}`;
    return date.toLocaleDateString('de-DE', { day: '2-digit', month: '2-digit', year: 'numeric' });
  }
}
