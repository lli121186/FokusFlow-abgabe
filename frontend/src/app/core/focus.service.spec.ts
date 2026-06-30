import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { FocusService } from './focus.service';
import { environment } from '../../environments/environment';

describe('FocusService', () => {
	let service: FocusService;
	let httpMock: HttpTestingController;

	beforeEach(() => {
		TestBed.configureTestingModule({
			providers: [
				provideHttpClient(),
				provideHttpClientTesting(),
				FocusService,
			],
		});
		service = TestBed.inject(FocusService);
		httpMock = TestBed.inject(HttpTestingController);
	});

	afterEach(() => httpMock.verify());

	it('should create the service', () => {
		expect(service).toBeTruthy();
	});

	it('getBlocks should call the authenticated focus-blocks endpoint', async () => {
		const promise = service.getBlocks();

		const req = httpMock.expectOne(`${environment.apiUrl}/api/v1/focus-blocks`);
		expect(req.request.method).toBe('GET');
		req.flush([{ id: 'focus-1', goal: 'Deep Work', startAt: '2026-06-30T08:00:00Z', endAt: '2026-06-30T09:00:00Z', status: 'PLANNED' }]);

		await expectAsync(promise).toBeResolvedTo(jasmine.arrayContaining([
			jasmine.objectContaining({ id: 'focus-1', goal: 'Deep Work' })
		]));
	});

	it('createBlock should post the payload', async () => {
		const payload = { goal: 'Write report' };
		const promise = service.createBlock(payload);

		const req = httpMock.expectOne(`${environment.apiUrl}/api/v1/focus-blocks`);
		expect(req.request.method).toBe('POST');
		expect(req.request.body).toEqual(payload);
		req.flush({ id: 'focus-2', ...payload });

		await expectAsync(promise).toBeResolvedTo(jasmine.objectContaining({ id: 'focus-2' }));
	});

	it('updateBlock should use PUT with the block id', async () => {
		const payload = { goal: 'Updated goal' };
		const promise = service.updateBlock('focus-3', payload);

		const req = httpMock.expectOne(`${environment.apiUrl}/api/v1/focus-blocks/focus-3`);
		expect(req.request.method).toBe('PUT');
		expect(req.request.body).toEqual(payload);
		req.flush({ id: 'focus-3', ...payload });

		await expectAsync(promise).toBeResolved();
	});

	it('deleteBlock should call DELETE with the block id', async () => {
		const promise = service.deleteBlock('focus-4');

		const req = httpMock.expectOne(`${environment.apiUrl}/api/v1/focus-blocks/focus-4`);
		expect(req.request.method).toBe('DELETE');
		req.flush({ deleted: true });

		await expectAsync(promise).toBeResolvedTo({ deleted: true });
	});

	it('start and finish should use PATCH transition endpoints', async () => {
		const startPromise = service.start('focus-5');
		const startReq = httpMock.expectOne(`${environment.apiUrl}/api/v1/focus-blocks/focus-5/start`);
		expect(startReq.request.method).toBe('PATCH');
		expect(startReq.request.body).toEqual({});
		startReq.flush({ status: 'STARTED' });
		await expectAsync(startPromise).toBeResolvedTo({ status: 'STARTED' });

		const finishPromise = service.finish('focus-5');
		const finishReq = httpMock.expectOne(`${environment.apiUrl}/api/v1/focus-blocks/focus-5/finish`);
		expect(finishReq.request.method).toBe('PATCH');
		expect(finishReq.request.body).toEqual({});
		finishReq.flush({ status: 'FINISHED' });
		await expectAsync(finishPromise).toBeResolvedTo({ status: 'FINISHED' });
	});
});
