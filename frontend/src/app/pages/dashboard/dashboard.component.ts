import { Component, OnInit, ViewEncapsulation, inject, AfterViewInit, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { GoalModalComponent } from '../goal-modal/goal-modal.component';
import { TodayOverviewComponent } from '../today-overview/today-overview.component';
import { Store } from '@ngrx/store';
import { Subscription } from 'rxjs';
import * as PlansActions from '../../store/plans/plans.actions';
import * as PlansSelectors from '../../store/plans/plans.selectors';
import * as FocusActions from '../../store/focus/focus.actions';
import * as RefActions from '../../store/reflections/reflections.actions';
import * as RefSelectors from '../../store/reflections/reflections.selectors';
import * as FocusSelectors from '../../store/focus/focus.selectors';

@Component({
  standalone: true,
  selector: 'app-dashboard',
  imports: [CommonModule, FormsModule, GoalModalComponent, TodayOverviewComponent],
  templateUrl: './dashboard.component.html',
  styleUrls: ['./dashboard.component.scss'],
  encapsulation: ViewEncapsulation.None
})
export class DashboardComponent implements OnInit, AfterViewInit, OnDestroy {
  private store = inject(Store);
  private subs = new Subscription();
  plans$ = this.store.select(PlansSelectors.selectAllPlans);
  blocks$ = this.store.select(FocusSelectors.selectFocusBlocks);
  reflections$ = this.store.select(RefSelectors.selectAllReflections);
  today = '';
  todaysBlocks: any[] = [];
  todaysReflections: any[] = [];
  title = 'Meine Woche';
  weekStart = '';
  // quickFocus inputs should come from the template (no hard-coded defaults)
  goal = '';
  startAt = '';
  endAt = '';
  goalModalOpen = false;

  ngOnInit() { this.store.dispatch(PlansActions.loadPlans()); this.setupToday(); }

  ngAfterViewInit() {
    // Initialize weekStart to current week's Monday so the UI shows the current week by default
    if (!this.weekStart) this.setCurrentWeek();
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
  }

  // call from template init lifecycle or ngOnInit update
  setupToday() {
    const now = new Date();
    const yyyy = now.getFullYear();
    const mm = String(now.getMonth() + 1).padStart(2, '0');
    const dd = String(now.getDate()).padStart(2, '0');
    this.today = `${yyyy}-${mm}-${dd}`;
    // load focus and reflections and compute today's lists
    this.store.dispatch(FocusActions.loadFocus());
    this.store.dispatch(RefActions.loadReflections());
    this.subs.add(
      this.blocks$.subscribe(b => {
        const arr = b || [];
        this.todaysBlocks = arr.filter((blk: any) => {
          if (!blk.startAt) return false;
          const d = new Date(blk.startAt);
          const key = `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`;
          return key === this.today;
        });
      })
    );

    this.subs.add(
      this.reflections$.subscribe(r => {
        const arr = r || [];
        this.todaysReflections = arr.filter((ref: any) =>
          ref.createdAt && (typeof ref.createdAt === 'string')
            ? ref.createdAt.startsWith(this.today)
            : (new Date(ref.createdAt)).toISOString().startsWith(this.today)
        );
      })
    );
  }

  setCurrentWeek() {
    const now = new Date();
    // getDay(): 0 (Sun) .. 6 (Sat). We want Monday as start of week.
    const day = now.getDay();
    // compute how many days to subtract to get Monday
    const diff = (day + 6) % 7; // if Monday (1) -> 0, Sunday (0) -> 6
    const monday = new Date(now);
    monday.setDate(now.getDate() - diff);
    const yyyy = monday.getFullYear();
    const mm = String(monday.getMonth() + 1).padStart(2, '0');
    const dd = String(monday.getDate()).padStart(2, '0');
    this.weekStart = `${yyyy}-${mm}-${dd}`;
  }

  createPlan() {
    this.store.dispatch(PlansActions.createPlan({ title: this.title, weekStart: this.weekStart }));
  }

  quickFocus() {
    const toIso = (s: string) => new Date(s).toISOString();
    this.store.dispatch(FocusActions.createFocus({ goal: this.goal, startAt: toIso(this.startAt), endAt: toIso(this.endAt) }));
    alert('Focus Block erstellt!');
  }

  openGoalModal() { this.goalModalOpen = true; }
  closeGoalModal() { this.goalModalOpen = false; }
  onGoalSave(data: { goal: string; startAt?: string; endAt?: string }) {
    const toIso = (s?: string) => s ? new Date(s).toISOString() : new Date().toISOString();
    this.store.dispatch(FocusActions.createFocus({ goal: data.goal, startAt: toIso(data.startAt), endAt: toIso(data.endAt) }));
    this.goal = '';
    this.startAt = '';
    this.endAt = '';
    this.goalModalOpen = false;
    alert('Ziel erstellt');
  }
}
