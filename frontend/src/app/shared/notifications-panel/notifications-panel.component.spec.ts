import { ComponentFixture, TestBed } from '@angular/core/testing';
import { CommonModule } from '@angular/common';
import { BehaviorSubject, of } from 'rxjs';
import { NotificationsPanelComponent } from './notifications-panel.component';
import { NotificationsService, Notification } from '../../core/notifications.service';

const makeNotification = (overrides: Partial<Notification> = {}): Notification => ({
  id: 'n1',
  title: 'Test',
  message: 'Test message',
  type: 'info',
  read: false,
  timestamp: new Date().toISOString(),
  ...overrides,
});

describe('NotificationsPanelComponent', () => {
  let component: NotificationsPanelComponent;
  let fixture: ComponentFixture<NotificationsPanelComponent>;
  let mockNotificationsService: jasmine.SpyObj<NotificationsService>;
  let notificationsSubject: BehaviorSubject<Notification[]>;
  let unreadSubject: BehaviorSubject<number>;

  beforeEach(async () => {
    notificationsSubject = new BehaviorSubject<Notification[]>([]);
    unreadSubject = new BehaviorSubject<number>(0);

    mockNotificationsService = jasmine.createSpyObj<NotificationsService>(
      'NotificationsService',
      ['markAsRead', 'markAllAsRead', 'deleteNotification'],
      {
        notifications$: notificationsSubject.asObservable(),
        unreadCount$: unreadSubject.asObservable(),
      }
    );
    mockNotificationsService.markAsRead.and.returnValue(Promise.resolve());
    mockNotificationsService.markAllAsRead.and.returnValue(Promise.resolve());
    mockNotificationsService.deleteNotification.and.returnValue(Promise.resolve());

    await TestBed.configureTestingModule({
      imports: [NotificationsPanelComponent, CommonModule],
      providers: [
        { provide: NotificationsService, useValue: mockNotificationsService },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(NotificationsPanelComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should start with panel hidden', () => {
    expect(component.showPanel).toBeFalse();
  });

  it('togglePanel should show and hide the panel', () => {
    component.togglePanel();
    expect(component.showPanel).toBeTrue();

    component.togglePanel();
    expect(component.showPanel).toBeFalse();
  });

  it('closePanel should hide the panel', () => {
    component.showPanel = true;
    component.closePanel();
    expect(component.showPanel).toBeFalse();
  });

  it('markAsRead should delegate to NotificationsService', () => {
    component.markAsRead('n1');
    expect(mockNotificationsService.markAsRead).toHaveBeenCalledWith('n1');
  });

  it('markAllAsRead should delegate to NotificationsService', () => {
    component.markAllAsRead();
    expect(mockNotificationsService.markAllAsRead).toHaveBeenCalled();
  });

  it('deleteNotification should stop propagation and delegate to service', () => {
    const event = new MouseEvent('click');
    spyOn(event, 'stopPropagation');

    component.deleteNotification(event, 'n1');

    expect(event.stopPropagation).toHaveBeenCalled();
    expect(mockNotificationsService.deleteNotification).toHaveBeenCalledWith('n1');
  });

  it('getIcon should return correct emoji per type', () => {
    expect(component.getIcon('info')).toBe('ℹ️');
    expect(component.getIcon('success')).toBe('✅');
    expect(component.getIcon('warning')).toBe('⚠️');
    expect(component.getIcon('error')).toBe('❌');
    expect(component.getIcon('unknown')).toBe('ℹ️');
  });

  describe('formatTime', () => {
    it('should return "Gerade eben" for timestamps under 1 minute ago', () => {
      const ts = new Date(Date.now() - 30 * 1000).toISOString();
      expect(component.formatTime(ts)).toBe('Gerade eben');
    });

    it('should return minutes label for recent timestamps', () => {
      const ts = new Date(Date.now() - 5 * 60 * 1000).toISOString();
      expect(component.formatTime(ts)).toBe('vor 5 Min');
    });

    it('should return hours label for timestamps over 1 hour ago', () => {
      const ts = new Date(Date.now() - 2 * 60 * 60 * 1000).toISOString();
      expect(component.formatTime(ts)).toBe('vor 2 Std');
    });

    it('should return day label for timestamps over 24 hours ago', () => {
      const ts = new Date(Date.now() - 2 * 24 * 60 * 60 * 1000).toISOString();
      expect(component.formatTime(ts)).toBe('vor 2 Tagen');
    });

    it('should return formatted date for timestamps over 7 days ago', () => {
      const old = new Date(2024, 0, 5);
      const result = component.formatTime(old.toISOString());
      expect(result).toContain('2024');
    });
  });

  it('should subscribe to notifications$ and unreadCount$ on init', () => {
    const notification = makeNotification();
    notificationsSubject.next([notification]);
    unreadSubject.next(1);
    fixture.detectChanges();

    let latestNotifications: Notification[] | undefined;
    component.notifications$.subscribe(n => (latestNotifications = n));
    expect(latestNotifications?.[0].id).toBe('n1');

    let latestUnread: number | undefined;
    component.unreadCount$.subscribe(c => (latestUnread = c));
    expect(latestUnread).toBe(1);
  });
});
