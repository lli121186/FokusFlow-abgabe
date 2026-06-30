import { Injectable } from '@angular/core';

@Injectable({
  providedIn: 'root'
})
export class NativeService {
  
  /**
   * Check if running in Capacitor environment
   */
  isNative(): boolean {
    return this.isCapacitorApp();
  }

  /**
   * Check if running in Capacitor app
   */
  isCapacitorApp(): boolean {
    return (window as any).capacitor !== undefined;
  }

  /**
   * Get platform information
   */
  getPlatform(): {
    isAndroid: boolean;
    isIos: boolean;
    isWeb: boolean;
    isNative: boolean;
  } {
    const ua = navigator.userAgent.toLowerCase();
    return {
      isAndroid: ua.includes('android'),
      isIos: ua.includes('iphone') || ua.includes('ipad'),
      isWeb: !this.isNative(),
      isNative: this.isNative()
    };
  }

  /**
   * Safe HTTP URL for Capacitor
   * In Capacitor, use relative URLs or full URLs with proper protocol
   */
  getApiUrl(endpoint: string): string {
    if (this.isNative()) {
      // In Capacitor, use full URL or relative path
      // Backend should handle CORS
      return endpoint; // Relative path works
    }
    return endpoint;
  }
}
