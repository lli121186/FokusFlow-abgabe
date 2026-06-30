import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { GoalsService } from './goals.service';

describe('GoalsService', () => {
  let service: GoalsService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        GoalsService,
      ],
    });
    service = TestBed.inject(GoalsService);
  });

  it('should create an instance', () => {
    expect(service).toBeTruthy();
  });

  it('should start with an empty goals list', () => {
    expect(service.getAll()).toEqual([]);
  });

  it('should clear the in-memory cache', () => {
    service.clear();
    expect(service.getAll()).toEqual([]);
  });
});
