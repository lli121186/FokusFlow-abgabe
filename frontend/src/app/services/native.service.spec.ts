import { TestBed } from '@angular/core/testing';
import { NativeService } from './native.service';

describe('NativeService', () => {
  let service: NativeService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [NativeService]
    });
    service = TestBed.inject(NativeService);
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  describe('isCapacitorApp', () => {
    it('should return false when capacitor is not defined', () => {
      // Arrange
      delete (window as any).capacitor;

      // Act
      const result = service.isCapacitorApp();

      // Assert
      expect(result).toBeFalse();
    });

    it('should return true when capacitor is defined', () => {
      // Arrange
      (window as any).capacitor = {};

      // Act
      const result = service.isCapacitorApp();

      // Assert
      expect(result).toBeTrue();

      // Cleanup
      delete (window as any).capacitor;
    });
  });

  describe('isNative', () => {
    it('should return false in web environment', () => {
      // Arrange
      delete (window as any).capacitor;

      // Act
      const result = service.isNative();

      // Assert
      expect(result).toBeFalse();
    });

    it('should return true in Capacitor environment', () => {
      // Arrange
      (window as any).capacitor = {};

      // Act
      const result = service.isNative();

      // Assert
      expect(result).toBeTrue();

      // Cleanup
      delete (window as any).capacitor;
    });
  });

  describe('getPlatform', () => {
    it('should detect web platform correctly', () => {
      // Arrange
      delete (window as any).capacitor;
      spyOnProperty(navigator, 'userAgent').and.returnValue('Mozilla/5.0');

      // Act
      const platform = service.getPlatform();

      // Assert
      expect(platform.isWeb).toBeTrue();
      expect(platform.isNative).toBeFalse();
      expect(platform.isAndroid).toBeFalse();
      expect(platform.isIos).toBeFalse();
    });

    it('should detect Android platform correctly', () => {
      // Arrange
      spyOnProperty(navigator, 'userAgent').and.returnValue(
        'Mozilla/5.0 (Linux; Android 11) AppleWebKit/537.36'
      );

      // Act
      const platform = service.getPlatform();

      // Assert
      expect(platform.isAndroid).toBeTrue();
      expect(platform.isIos).toBeFalse();
    });

    it('should detect iOS (iPhone) platform correctly', () => {
      // Arrange
      spyOnProperty(navigator, 'userAgent').and.returnValue(
        'Mozilla/5.0 (iPhone; CPU iPhone OS 14_0 like Mac OS X) AppleWebKit/605.1.15'
      );

      // Act
      const platform = service.getPlatform();

      // Assert
      expect(platform.isIos).toBeTrue();
      expect(platform.isAndroid).toBeFalse();
    });

    it('should detect iOS (iPad) platform correctly', () => {
      // Arrange
      spyOnProperty(navigator, 'userAgent').and.returnValue(
        'Mozilla/5.0 (iPad; CPU OS 14_0 like Mac OS X) AppleWebKit/605.1.15'
      );

      // Act
      const platform = service.getPlatform();

      // Assert
      expect(platform.isIos).toBeTrue();
      expect(platform.isAndroid).toBeFalse();
    });

    it('should mark as native when Capacitor is present', () => {
      // Arrange
      (window as any).capacitor = {};
      spyOnProperty(navigator, 'userAgent').and.returnValue(
        'Mozilla/5.0 (Linux; Android 11)'
      );

      // Act
      const platform = service.getPlatform();

      // Assert
      expect(platform.isNative).toBeTrue();
      expect(platform.isWeb).toBeFalse();
      expect(platform.isAndroid).toBeTrue();

      // Cleanup
      delete (window as any).capacitor;
    });
  });

  describe('getApiUrl', () => {
    it('should return endpoint as-is in web environment', () => {
      // Arrange
      delete (window as any).capacitor;
      const endpoint = '/api/v1/test';

      // Act
      const result = service.getApiUrl(endpoint);

      // Assert
      expect(result).toBe(endpoint);
    });

    it('should return endpoint as-is in native environment', () => {
      // Arrange
      (window as any).capacitor = {};
      const endpoint = '/api/v1/test';

      // Act
      const result = service.getApiUrl(endpoint);

      // Assert
      expect(result).toBe(endpoint);

      // Cleanup
      delete (window as any).capacitor;
    });

    it('should handle full URLs', () => {
      // Arrange
      const endpoint = 'https://api.example.com/v1/test';

      // Act
      const result = service.getApiUrl(endpoint);

      // Assert
      expect(result).toBe(endpoint);
    });
  });
});
