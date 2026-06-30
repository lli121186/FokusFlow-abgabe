import { Component, OnInit, OnDestroy, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { TranslateModule, TranslateService } from '@ngx-translate/core';
import { FocusService } from '../../core/focus.service';
import { ReflectionsService } from '../../core/reflections.service';
import { PreferencesService } from '../../core/preferences.service';
import { NotificationsService } from '../../core/notifications.service';
import { FocusBlock, Reflection, formatDateTimeGerman } from '../../shared/types';
import { DayGoal } from '../../core/goals.service';
import { WorkspaceService } from '../../core/workspace.service';
import * as GoalsSelectors from '../../store/goals/goals.selectors';
import * as GoalsActions from '../../store/goals/goals.actions';
import { Store } from '@ngrx/store';
import * as FocusActions from '../../store/focus/focus.actions';
import * as FocusSelectors from '../../store/focus/focus.selectors';
import * as PrefSelectors from '../../store/preferences/preferences.selectors';
import * as RefSelectors from '../../store/reflections/reflections.selectors';
import * as RefActions from '../../store/reflections/reflections.actions';
import { Subscription } from 'rxjs';

@Component({
  selector: 'app-today-overview',
  standalone: true,
  imports: [CommonModule, FormsModule, TranslateModule],
  templateUrl: './today-overview.component.html',
  styleUrls: ['./today-overview.component.css']
})
export class TodayOverviewComponent implements OnInit, OnDestroy {
  private focusService = inject(FocusService);
  private reflectionsService = inject(ReflectionsService);
  private prefsService = inject(PreferencesService);
  private workspace = inject(WorkspaceService);
  private translate = inject(TranslateService);
  private store = inject(Store);
  private router = inject(Router);
  private notifications = inject(NotificationsService);
  private subs = new Subscription();

  userName = 'User';
  greeting = '';
  dateLabel = '';

  dayGoals: { id: string; title: string; completed?: boolean }[] = [];

  currentFocusBlock: FocusBlock | null = null;

  dayTimeline: { time: string; label?: string }[] = [];
  todaysReflections: Reflection[] = [];

  // small reflection form
  showReflectionForm = false;
  reflectionScore = 5;
  reflectionNote = '';

  dayReview: { average?: number; count: number } = { count: 0 };

  // Helper for German date-time formatting
  formatDateTime = formatDateTimeGerman;

  // add goal modal
  showAddGoalModal = false;
  newGoalTitle = '';

  // goal scoring
  showScoreGoalModal = false;
  selectedGoal: any = null;
  goalScoreValue = 5;

  // goal reflection
  showGoalReflectionModal = false;
  goalReflectionScore = 5;
  goalReflectionNote = '';

  ngOnInit(): void {
    this.setGreeting();
    this.setDateLabel();
    this.subs.add(
      this.translate.onLangChange.subscribe(() => {
        this.setGreeting();
        this.setDateLabel();
      })
    );
    // preferences from store
    this.subs.add(
      this.store.select(PrefSelectors.selectMyPreferences).subscribe(p => {
        if (p && p.name) this.userName = p.name;
      })
    );

    // reflections from store (optional summary)
    this.subs.add(
      this.store.select(RefSelectors.selectAllReflections).subscribe(refs => {
        try {
          const workspaceId = this.workspace.getCurrentWorkspaceId();
          const now = new Date();
          const todayKey = `${now.getFullYear()}-${String(now.getMonth()+1).padStart(2,'0')}-${String(now.getDate()).padStart(2,'0')}`;
          this.todaysReflections = (refs || [])
            .filter(r => !workspaceId || !r.workspaceId || r.workspaceId === workspaceId)
            .filter(r => (r.createdAt || '').startsWith(todayKey));
          // compute simple day review (avg score)
          const scores = this.todaysReflections.map(r => typeof r.score === 'number' ? r.score : NaN).filter(s => !isNaN(s));
          this.dayReview.count = this.todaysReflections.length;
          this.dayReview.average = scores.length ? Math.round((scores.reduce((a,b)=>a+b,0)/scores.length) * 10) / 10 : undefined;
        } catch (e) {
          this.todaysReflections = [];
        }
      })
    );

    // focus blocks from store -> update view
    this.subs.add(
      this.store.select(FocusSelectors.selectFocusBlocks).subscribe(blocks => {
        this.updateFromBlocks(blocks || []);
      })
    );

    // load initial data via store
    this.store.dispatch(FocusActions.loadFocus());
    // preferences and reflections should be loaded elsewhere (effects run globally)
    // subscribe to goals from store and populate dayGoals for today
    this.subs.add(this.store.select(GoalsSelectors.selectAllGoals).subscribe(gs => {
      this.loadLocalGoalsFromStore(gs);
    }));
    // trigger initial load for today's goals
    this.store.dispatch(GoalsActions.loadGoals({ date: this.getTodayKey() }));
  }

  private setDateLabel() {
    const d = new Date();
    const opts: Intl.DateTimeFormatOptions = { weekday: 'long', day: 'numeric', month: 'long' };
    const localeMap: Record<string, string> = { de: 'de-DE', en: 'en-US', fr: 'fr-FR' };
    const locale = localeMap[this.translate.currentLang] || 'en-US';
    this.dateLabel = d.toLocaleDateString(locale, opts);
  }

  private setGreeting() {
    const hour = new Date().getHours();
    const key = hour < 12 ? 'TODAY.GREETING_MORNING' : hour < 18 ? 'TODAY.GREETING_AFTERNOON' : 'TODAY.GREETING_EVENING';
    this.greeting = this.translate.instant(key);
  }

  private getTodayKey(): string {
    const now = new Date();
    return `${now.getFullYear()}-${String(now.getMonth()+1).padStart(2,'0')}-${String(now.getDate()).padStart(2,'0')}`;
  }

  private loadLocalGoalsFromStore(goals: DayGoal[]) {
    const todayKey = this.getTodayKey();
    try {
      // Filter goals for today from the store state (server data already scoped by date)
      const list = (goals || []).filter(g =>
        (g.date === todayKey || g.goalDate === todayKey) && !g.attachedToFocusId
      );
      this.dayGoals = list.map((g: DayGoal) => ({
        id: g.id,
        title: g.title,
        completed: g.completed || false,
        score: g.score
      }));
    } catch (e) {
      this.dayGoals = [];
    }
  }

  private updateFromBlocks(blocks: FocusBlock[]) {
    const now = new Date();
    const todayKey = `${now.getFullYear()}-${String(now.getMonth()+1).padStart(2,'0')}-${String(now.getDate()).padStart(2,'0')}`;
    const todays = (blocks || []).filter(b => b.startAt && b.startAt.startsWith(todayKey)).map(b => {
      try {
        const endMs = b.endAt ? new Date(b.endAt).getTime() : 0;
        const nowMs = Date.now();
        if ((b.status || 'PLANNED') === 'PLANNED' && endMs && endMs < nowMs) {
          return { ...b, status: 'MISSED' } as FocusBlock;
        }
      } catch {}
      return b;
    });

    // prefer blocks where current time is within [startAt, endAt)
    const inWindow = todays.filter(b => {
      try {
        const s = new Date(b.startAt).getTime();
        const e = b.endAt ? new Date(b.endAt).getTime() : (s + 60 * 60 * 1000); // default 1h if no end
        const nowT = Date.now();
        return s <= nowT && nowT < e;
      } catch (e) {
        return false;
      }
    });

    let chosen: FocusBlock | null = null;
    if (inWindow.length) {
      // if multiple overlapping, pick the one that started most recently
      chosen = inWindow.sort((a, b) => new Date(b.startAt).getTime() - new Date(a.startAt).getTime())[0];
    } else {
      // fallback: prefer explicit 'active' status
      const activeStatus = todays.find(b => (b.status || '').toLowerCase() === 'active') || null;
      chosen = activeStatus || (todays.length ? todays[0] : null);
    }

    this.currentFocusBlock = chosen;

    // timeline
    const times = new Map<string, string>();
    todays.forEach(b => {
      try {
        const t = new Date(b.startAt).toLocaleTimeString('de-DE', { hour: '2-digit', minute: '2-digit' });
        times.set(t, b.goal || 'Fokus');
      } catch { }
    });
    this.dayTimeline = Array.from(times.entries()).map(([time, label]) => ({ time, label }));
  }

  toggleGoal(goal: { id: string; title: string; completed?: boolean; score?: number }) {
    goal.completed = !goal.completed;
    // Persist via NgRx so the HTTP call goes through effects
    this.store.dispatch(GoalsActions.updateGoal({ id: goal.id, changes: { completed: goal.completed } }));
  }

  async startCurrentFocusBlock() {
    if (!this.currentFocusBlock) return;
    try {
      // Dispatch NgRx action so Effects handle API call and reload. The store subscription
      // will update the component when blocks are reloaded.
      this.store.dispatch(FocusActions.startFocus({ id: this.currentFocusBlock.id }));
      this.notifications.showToast(
        '▶️ Focus Block gestartet',
        `"${this.currentFocusBlock.goal}" wurde gestartet`,
        'success'
      );
    } catch (e) {
      console.warn('Could not start focus block', e);
      this.notifications.showToast(
        '❌ Fehler',
        'Focus Block konnte nicht gestartet werden',
        'error'
      );
    }
  }

  async finishCurrentFocusBlock() {
    if (!this.currentFocusBlock) return;
    try {
      this.store.dispatch(FocusActions.finishFocus({ id: this.currentFocusBlock.id }));
      this.notifications.showToast(
        '✅ Focus Block abgeschlossen',
        `"${this.currentFocusBlock.goal}" wurde erfolgreich abgeschlossen`,
        'success'
      );
    } catch (e) {
      console.warn('Could not finish focus block', e);
      this.notifications.showToast(
        '❌ Fehler',
        'Focus Block konnte nicht abgeschlossen werden',
        'error'
      );
    }
  }

  getStatusText(status?: string): string {
    const statusMap: Record<string, string> = {
      'PLANNED': '📋 Geplant',
      'STARTED': '▶️ Läuft',
      'PAUSED': '⏸ Pausiert',
      'FINISHED': '✅ Abgeschlossen',
      'MISSED': '⚠️ Verpasst'
    };
    return statusMap[status || 'PLANNED'] || status || 'PLANNED';
  }

  getStatusColor(status?: string): string {
    const colorMap: Record<string, string> = {
      'PLANNED': '#6b7280',
      'STARTED': '#10b981',
      'PAUSED': '#f59e0b',
      'FINISHED': '#3b82f6',
      'MISSED': '#ef4444'
    };
    return colorMap[status || 'PLANNED'] || '#6b7280';
  }

  submitReflection() {
    if (!this.currentFocusBlock) return;
    const payload = { focusBlockId: this.currentFocusBlock.id, score: Number(this.reflectionScore), note: (this.reflectionNote || '').trim() };
    try {
      this.store.dispatch(RefActions.createReflection(payload));
      // reset form
      this.reflectionScore = 5;
      this.reflectionNote = '';
      this.showReflectionForm = false;
    } catch (e) {
      console.warn('Could not dispatch createReflection', e);
    }
  }

  ngOnDestroy(): void {
    this.subs.unsubscribe();
  }

  addFocusBlock() {
    this.router.navigate(['/focus']);
  }

  addGoal() {
    this.showAddGoalModal = true;
  }

  // compute readable text color on top of a background color
  getTextColor(color?: string | null): string {
    try {
      if (!color) return '#000';
      const c = color.trim();
      let r = 0, g = 0, b = 0;
      if (c.startsWith('#')) {
        const hex = c.substring(1);
        if (hex.length === 3) {
          r = parseInt(hex[0] + hex[0], 16);
          g = parseInt(hex[1] + hex[1], 16);
          b = parseInt(hex[2] + hex[2], 16);
        } else if (hex.length === 6) {
          r = parseInt(hex.substring(0, 2), 16);
          g = parseInt(hex.substring(2, 4), 16);
          b = parseInt(hex.substring(4, 6), 16);
        } else {
          return '#000';
        }
      } else if (c.startsWith('rgb')) {
        const parts = c.replace(/[^0-9,]/g, '').split(',').map(p => parseInt(p.trim(), 10));
        if (parts.length >= 3) { r = parts[0]; g = parts[1]; b = parts[2]; }
      } else {
        return '#000';
      }
      const lum = (0.2126 * (r / 255) + 0.7152 * (g / 255) + 0.0722 * (b / 255));
      return lum > 0.6 ? '#000' : '#fff';
    } catch (e) {
      return '#000';
    }
  }

  submitAddGoal() {
    const title = (this.newGoalTitle || '').trim();
    if (!title) return;
    // attach to today
    const now = new Date();
    const todayKey = `${now.getFullYear()}-${String(now.getMonth()+1).padStart(2,'0')}-${String(now.getDate()).padStart(2,'0')}`;
    try {
      this.store.dispatch(GoalsActions.addGoal({ goal: { title, date: todayKey } }));
      this.newGoalTitle = '';
      this.showAddGoalModal = false;
    } catch (e) {
      console.warn('Could not dispatch addGoal', e);
    }
  }

  cancelAddGoal() {
    this.newGoalTitle = '';
    this.showAddGoalModal = false;
  }

  scoreGoal(goal: any) {
    this.selectedGoal = goal;
    this.goalScoreValue = goal.score || 5;
    this.showScoreGoalModal = true;
  }

  submitScoreGoal() {
    if (!this.selectedGoal) return;
    // Persist via NgRx so the HTTP call goes through effects
    this.store.dispatch(GoalsActions.updateGoal({ id: this.selectedGoal.id, changes: { score: this.goalScoreValue } }));
    this.selectedGoal.score = this.goalScoreValue;
    this.showScoreGoalModal = false;
    this.selectedGoal = null;
  }

  cancelScoreGoal() {
    this.showScoreGoalModal = false;
    this.selectedGoal = null;
  }

  openGoalReflection(goal: any) {
    this.selectedGoal = goal;
    this.goalReflectionScore = 5;
    this.goalReflectionNote = '';
    this.showGoalReflectionModal = true;
  }

  submitGoalReflection() {
    if (!this.selectedGoal) return;
    const payload = { 
      goalId: this.selectedGoal.id, 
      score: Number(this.goalReflectionScore), 
      note: (this.goalReflectionNote || '').trim() 
    };
    try {
      this.store.dispatch(RefActions.createReflection(payload));
      this.goalReflectionScore = 5;
      this.goalReflectionNote = '';
      this.showGoalReflectionModal = false;
      this.selectedGoal = null;
    } catch (e) {
      console.warn('Could not dispatch goal reflection', e);
    }
  }

  cancelGoalReflection() {
    this.showGoalReflectionModal = false;
    this.selectedGoal = null;
    this.goalReflectionNote = '';
  }

  openWeekView() {
    this.router.navigate(['/focus']);
  }
}
