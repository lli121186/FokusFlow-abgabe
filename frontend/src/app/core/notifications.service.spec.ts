import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { firstValueFrom } from 'rxjs';
import { NotificationsService } from './notifications.service';

describe('NotificationsService', () => {
  let service: NotificationsService;

  beforeEach(() => {
    let now = 1700000000000;
    spyOn(Date, 'now').and.callFake(() => now++);

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        NotificationsService,
      ],
    });
    service = TestBed.inject(NotificationsService);
  });

  it('should start with no notifications and zero unread count', async () => {
    await expectAsync(firstValueFrom(service.notifications$)).toBeResolvedTo([]);
    await expectAsync(firstValueFrom(service.unreadCount$)).toBeResolvedTo(0);
  });

  it('addNotification should prepend unread notifications and update unread count', async () => {
    service.addNotification({ title: 'Focus', message: 'Time to start', type: 'info' });
    service.addNotification({ title: 'Goal', message: 'Completed', type: 'success' });

    const notifications = await firstValueFrom(service.notifications$);
    const unread = await firstValueFrom(service.unreadCount$);

    expect(notifications.length).toBe(2);
    expect(notifications[0].title).toBe('Goal');
    expect(notifications.every(n => n.read === false)).toBeTrue();
    expect(unread).toBe(2);
  });

  it('markAsRead should only mark the selected notification', async () => {
    service.addNotification({ title: 'One', message: 'First', type: 'info' });
    service.addNotification({ title: 'Two', message: 'Second', type: 'warning' });
    const [latest] = await firstValueFrom(service.notifications$);

    await service.markAsRead(latest.id);

    const notifications = await firstValueFrom(service.notifications$);
    const unread = await firstValueFrom(service.unreadCount$);
    expect(notifications.find(n => n.id === latest.id)?.read).toBeTrue();
    expect(unread).toBe(1);
  });

  it('markAllAsRead and clearAll should update unread count', async () => {
    service.addNotification({ title: 'One', message: 'First', type: 'info' });
    service.addNotification({ title: 'Two', message: 'Second', type: 'warning' });

    await service.markAllAsRead();
    expect(await firstValueFrom(service.unreadCount$)).toBe(0);

    service.clearAll();
    expect(await firstValueFrom(service.notifications$)).toEqual([]);
  });

  it('deleteNotification should remove only the selected notification', async () => {
    service.addNotification({ title: 'Keep', message: 'First', type: 'info' });
    service.addNotification({ title: 'Delete', message: 'Second', type: 'error' });
    const notificationsBefore = await firstValueFrom(service.notifications$);
    const toDelete = notificationsBefore[0];

    await service.deleteNotification(toDelete.id);

    const notifications = await firstValueFrom(service.notifications$);
    expect(notifications.length).toBe(1);
    expect(notifications[0].title).toBe('Keep');
  });
});
