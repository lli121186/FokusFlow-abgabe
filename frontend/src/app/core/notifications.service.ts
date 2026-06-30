import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { BehaviorSubject, Observable, firstValueFrom } from 'rxjs';
import { environment } from '../../environments/environment';

export interface Notification {
  id: string;
  title: string;
  message: string;
  type: 'info' | 'success' | 'warning' | 'error';
  timestamp: string;
  read: boolean;
  actionUrl?: string;
}

@Injectable({ providedIn: 'root' })
export class NotificationsService {
  private http = inject(HttpClient);
  private notificationsSubject = new BehaviorSubject<Notification[]>([]);
  public notifications$ = this.notificationsSubject.asObservable();
  private unreadCountSubject = new BehaviorSubject<number>(0);
  public unreadCount$ = this.unreadCountSubject.asObservable();

  // Local in-memory notifications for demo purposes
  private localNotifications: Notification[] = [];

  constructor() {
    // Load initial notifications
    this.loadNotifications();
  }

  async loadNotifications(): Promise<void> {
    try {
      // For now, use local notifications. In production, fetch from backend:
      // const notifications = await firstValueFrom(this.http.get<Notification[]>(`${environment.apiUrl}/notifications`));
      this.updateNotifications(this.localNotifications);
    } catch (error) {
      console.error('Failed to load notifications', error);
    }
  }

  private updateNotifications(notifications: Notification[]): void {
    this.notificationsSubject.next(notifications);
    this.unreadCountSubject.next(notifications.filter(n => !n.read).length);
  }

  addNotification(notification: Omit<Notification, 'id' | 'timestamp' | 'read'>): void {
    const newNotification: Notification = {
      ...notification,
      id: Date.now().toString(),
      timestamp: new Date().toISOString(),
      read: false
    };
    this.localNotifications = [newNotification, ...this.localNotifications];
    this.updateNotifications(this.localNotifications);
  }

  async markAsRead(id: string): Promise<void> {
    const notification = this.localNotifications.find(n => n.id === id);
    if (notification) {
      notification.read = true;
      this.updateNotifications(this.localNotifications);
    }
  }

  async markAllAsRead(): Promise<void> {
    this.localNotifications.forEach(n => n.read = true);
    this.updateNotifications(this.localNotifications);
  }

  async deleteNotification(id: string): Promise<void> {
    this.localNotifications = this.localNotifications.filter(n => n.id !== id);
    this.updateNotifications(this.localNotifications);
  }

  clearAll(): void {
    this.localNotifications = [];
    this.updateNotifications([]);
  }

  // Helper to show toast notifications
  showToast(title: string, message: string, type: 'info' | 'success' | 'warning' | 'error' = 'info'): void {
    this.addNotification({ title, message, type });
  }
}
