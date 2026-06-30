import { Injectable } from '@angular/core';
import { inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { PushNotifications } from '@capacitor/push-notifications';
import { Capacitor } from '@capacitor/core';

@Injectable({
  providedIn: 'root'
})
export class PushNotificationsService {
  private http = inject(HttpClient);

  /**
   * Initialize Push Notifications
   * - Request permissions (Android 13+)
   * - Register for push notifications
   * - Setup event listeners
   */
  async initializePushNotifications(): Promise<void> {
    // Nur auf native Plattformen
    if (!this.isNativePlatform()) {
      return;
    }

    try {
      // Request permissions
      const permStatus = await PushNotifications.requestPermissions();
      if (permStatus.receive === 'granted') {
        // Register for push notifications
        await PushNotifications.register();
      } else {
        console.warn('Push notification permission denied');
      }

      // Setup event listeners
      this.setupPushListeners();
    } catch (error) {
      console.error('Failed to initialize push notifications:', error);
    }
  }

  /**
   * Setup push notification event listeners
   */
  private setupPushListeners(): void {
    // Handle registration token
    PushNotifications.addListener(
      'registration',
      (token: any) => {
        this.sendTokenToBackend(token.value);
      }
    );

    // Handle received push notification
    PushNotifications.addListener(
      'pushNotificationReceived',
      (notification: any) => {
        this.handleNotificationReceived(notification);
      }
    );

    // Handle push notification action (tap)
    PushNotifications.addListener(
      'pushNotificationActionPerformed',
      (notification: any) => {
        this.handleNotificationAction(notification);
      }
    );

    // Handle registration errors
    PushNotifications.addListener(
      'registrationError',
      (error: any) => {
        console.error('Push notification registration error:', error.error);
      }
    );
  }

  /**
   * Send FCM token to backend for registration
   */
  private sendTokenToBackend(token: string): void {
    this.http.post('/api/v1/notifications/fcm-token', {
      fcmToken: token,
      platform: 'android'
    }).subscribe({
      next: (response) => {
      },
      error: (error) => {
        console.error('Failed to register FCM token:', error);
      }
    });
  }

  /**
   * Handle received push notification
   */
  private handleNotificationReceived(notification: any): void {
    const data = notification.data;
    const title = notification.title || 'FokusFlow';
    const message = notification.body || '';
    // Show local notification
    this.showLocalNotification(title, message, data);
  }

  /**
   * Handle push notification action (user tapped notification)
   */
  private handleNotificationAction(notification: any): void {
    const data = notification.notification?.data || {};
    const type = data.type;
    // Navigate based on notification type
    switch (type) {
      case 'goal_achieved':
        // Navigate to goals
        // this.router.navigate(['/today-overview'], { fragment: 'goals' });
        break;
      case 'reminder':
        // Navigate to today overview
        // this.router.navigate(['/today-overview']);
        break;
      case 'daily_summary':
        // Navigate to analytics or summary
        // this.router.navigate(['/analytics']);
        break;
      default:
    }
  }

  /**
   * Show local notification (for development/testing)
   */
  private async showLocalNotification(
    title: string,
    message: string,
    data?: any
  ): Promise<void> {
    // Note: Requires @capacitor/local-notifications
    // For now, just log
  }

  /**
   * Check if running on native platform
   */
  private isNativePlatform(): boolean {
    return Capacitor.isNativePlatform();
  }

  /**
   * Get current FCM token (for debugging)
   */
  async getRegistrationId(): Promise<string> {
    try {
      const token = (await PushNotifications as any).getToken?.();
      return token?.value || '';
    } catch (error) {
      console.error('Failed to get FCM token:', error);
      return '';
    }
  }
}
