import { Component, OnInit, ViewEncapsulation, inject, OnDestroy, AfterViewInit, ViewChild, ElementRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { TranslateModule } from '@ngx-translate/core';
import { GoalModalComponent } from '../goal-modal/goal-modal.component';
import { FocusDndComponent } from '../focus-dnd/focus-dnd.component';
import { FocusBlock, formatDateTimeGerman } from '../../shared/types';
import { WeekEntry } from '../../core/week.service';
import { Store } from '@ngrx/store';
import { DayGoal } from '../../core/goals.service';
import * as GoalsActions from '../../store/goals/goals.actions';
import * as GoalsSelectors from '../../store/goals/goals.selectors';
import * as FocusActions from '../../store/focus/focus.actions';
import * as FocusSelectors from '../../store/focus/focus.selectors';
import * as WeeksActions from '../../store/weeks/weeks.actions';
import * as RefActions from '../../store/reflections/reflections.actions';
import * as RefSelectors from '../../store/reflections/reflections.selectors';
import { Subscription } from 'rxjs';
import { FocusRealtimeService } from '../../core/focus-realtime.service';

@Component({
  standalone: true,
  selector: 'app-focus',
  imports: [CommonModule, FormsModule, GoalModalComponent, FocusDndComponent, TranslateModule],
  templateUrl: './focus.component.html',
  styleUrls: ['./focus.component.scss'],
  encapsulation: ViewEncapsulation.None
})
export class FocusComponent implements OnInit, AfterViewInit, OnDestroy {
  private store = inject(Store);
  private realtimeService = inject(FocusRealtimeService);
  blocks$ = this.store.select(FocusSelectors.selectFocusBlocks);
  loading$ = this.store.select(FocusSelectors.selectFocusLoading);

  // weeks
  weeks$ = this.store.select((state: any) => state.weeks?.weeks ?? []);
  selectedWeek$ = this.store.select((state: any) => state.weeks?.selectedWeekStart ?? null);
  days: { label: string; date: string; displayDate: string }[] = [];
  // local cache of weeks and selected week start for prev/next navigation
  weeksList: WeekEntry[] = [];
  selectedWeekStart: string | null = null;
  // convenience getter for template
  get selectedWeekEntry(): WeekEntry | undefined {
    return this.weeksList.find(w => w.weekStart === this.selectedWeekStart);
  }

  canPrev(): boolean {
    if (!this.weeksList || !this.selectedWeekStart) return false;
    const idx = this.weeksList.findIndex(w => w.weekStart === this.selectedWeekStart);
    return idx > 0;
  }

  canNext(): boolean {
    if (!this.weeksList || !this.selectedWeekStart) return false;
    const idx = this.weeksList.findIndex(w => w.weekStart === this.selectedWeekStart);
    return idx >= 0 && idx < this.weeksList.length - 1;
  }
  private subs = new Subscription();
  // local in-memory goals mirror from store
  goalsList: DayGoal[] = [];
  
  // Helper for German date-time formatting
  formatDateTime = formatDateTimeGerman;
  // editing state for day-goals
  modalEditGoal: DayGoal | null = null;
  modalForDate: string | null = null;
  modalForFocusId: string | null = null;
  // grid: for each date string -> array of 24 arrays (blocks per hour)
  dayGrid: Record<string, FocusBlock[][]> = {};
  // full day hours 0..23; UI will initially scroll to 8:00
  hours: number[] = Array.from({ length: 24 }, (_, i) => i);

  @ViewChild('weekGridWrapper') private weekGridWrapper!: ElementRef<HTMLDivElement>;
  private latestBlocks: FocusBlock[] = [];
  private latestReflections: any[] = [];
  dayPopupDate: string | null = null;
  dayPopupReflections: any[] = [];
  // track expanded state for goals lists per date
  expandedDayGoals = new Set<string>();
  // track expanded reflections per date
  expandedDayReflections = new Set<string>();
  // selection/drag state
  isSelecting = false;
  selectStartDate: string | null = null;
  selectStartHour: number | null = null;
  selectEndHour: number | null = null;
  // modal prefill for drag-created block
  modalPrefillStart: string | null = null;
  modalPrefillEnd: string | null = null;
  // DnD modal state
  dndOpen = false;
  dndStart: string | null = null;
  dndEnd: string | null = null;
  // when opening DnD for an existing block, pass it here
  dndExistingBlock: any | null = null;

  // input-bound values
  goal = '';
  startAt = '';
  endAt = '';

  // (test UI removed: chips demo toggle removed)

  ngOnInit() {
    this.store.dispatch(FocusActions.loadFocus());
    this.store.dispatch(WeeksActions.loadWeeks());
    
    // Connect to SSE for real-time updates
    this.realtimeService.connect();
    
    // Subscribe to real-time focus events and reload data
    this.subs.add(
      this.realtimeService.onFocusCreated.subscribe(() => {
        this.store.dispatch(FocusActions.loadFocus());
      })
    );
    
    this.subs.add(
      this.realtimeService.onFocusUpdated.subscribe(() => {
        this.store.dispatch(FocusActions.loadFocus());
      })
    );
    
    this.subs.add(
      this.realtimeService.onFocusDeleted.subscribe(() => {
        this.store.dispatch(FocusActions.loadFocus());
      })
    );
    
    this.subs.add(
      this.realtimeService.onFocusStarted.subscribe(() => {
        this.store.dispatch(FocusActions.loadFocus());
      })
    );
    
    this.subs.add(
      this.realtimeService.onFocusFinished.subscribe(() => {
        this.store.dispatch(FocusActions.loadFocus());
      })
    );
    
    this.subs.add(
      this.realtimeService.onConnectionChange.subscribe((connected) => {
      })
    );
    
    // 
    // keep local weeks list for navigation and auto-select current week
    this.subs.add(
      this.weeks$.subscribe((w) => { 
        this.weeksList = w || [];
        // Auto-select the current week if no week is selected yet
        if (this.weeksList.length > 0 && !this.selectedWeekStart) {
          const currentWeekStart = this.getCurrentWeekStart();
          const currentWeek = this.weeksList.find(week => week.weekStart === currentWeekStart);
          if (currentWeek) {
            this.selectWeek(currentWeek.weekStart);
          } else {
            // If current week not in list, select the closest week (first one that's >= current)
            const nextWeek = this.weeksList.find(w => w.weekStart >= currentWeekStart);
            if (nextWeek) {
              this.selectWeek(nextWeek.weekStart);
            } else if (this.weeksList.length > 0) {
              // Fallback: select the last week in the list
              this.selectWeek(this.weeksList[this.weeksList.length - 1].weekStart);
            }
          }
        }
      })
    );
    
    // Recompute days whenever selected week changes
    this.subs.add(
      this.selectedWeek$.subscribe((ws) => {
        this.selectedWeekStart = ws;
        if (ws) this.days = this.computeWeekDays(ws);
        else this.days = [];
        // recompute grid with latest blocks when days change
        this.updateGrid(this.latestBlocks);
        // after re-render, ensure view is scrolled to default hour
        setTimeout(() => this.scrollToHour(7), 50);
      })
    );
    this.subs.add(
      this.blocks$.subscribe((blocks) => { this.latestBlocks = blocks || []; this.updateGrid(this.latestBlocks); })
    );

    // subscribe to reflections for day-popup listing
    this.subs.add(
      this.store.select(RefSelectors.selectAllReflections).subscribe(refs => { this.latestReflections = refs || []; })
    );
    this.subs.add(
      this.blocks$.subscribe((blocks) => {
        try {
          const list = blocks || [];
          for (const b of list) {
          }
        } catch (e) {}
      })
    );
    // subscribe to goals in the store
    this.subs.add(this.store.select(GoalsSelectors.selectAllGoals).subscribe(gs => { this.goalsList = gs || []; }));
    // attach mouseup to finalize drag selection
    this.onMouseUpBound = this.onMouseUp.bind(this);
    window.addEventListener('mouseup', this.onMouseUpBound);
  }

  ngAfterViewInit(): void {
    // ensure the DOM is rendered then scroll the grid to 07:00
    setTimeout(() => this.scrollToHour(7), 50);
  }

  private scrollToHour(hour: number) {
    try {
      const wrapper = this.weekGridWrapper?.nativeElement || document.querySelector('.week-grid-wrapper') as HTMLElement | null;
      if (!wrapper) return;
      const row = wrapper.querySelector(`[data-hour="${hour}"]`) as HTMLElement | null;
      if (!row) return;
      const wrapperRect = wrapper.getBoundingClientRect();
      const rowRect = row.getBoundingClientRect();
      // header height must be taken into account so the row is visible below sticky header
      const headerHeight = 56; // should match CSS
      const delta = rowRect.top - wrapperRect.top - headerHeight;
      // set scrollTop to ensure deterministic positioning
      wrapper.scrollTop = wrapper.scrollTop + delta;
    } catch (err) {
      // no-op
    }
  }

  selectWeek(weekStart: string) {
    this.store.dispatch(WeeksActions.selectWeek({ weekStart }));
  }

  prevWeek() {
    if (!this.weeksList || !this.selectedWeekStart) return;
    const idx = this.weeksList.findIndex(w => w.weekStart === this.selectedWeekStart);
    if (idx > 0) {
      const prev = this.weeksList[idx - 1];
      this.selectWeek(prev.weekStart);
      // reload weeks when navigating
      this.store.dispatch(WeeksActions.loadWeeks());
    }
  }

  nextWeek() {
    if (!this.weeksList || !this.selectedWeekStart) return;
    const idx = this.weeksList.findIndex(w => w.weekStart === this.selectedWeekStart);
    if (idx >= 0 && idx < this.weeksList.length - 1) {
      const nxt = this.weeksList[idx + 1];
      this.selectWeek(nxt.weekStart);
      // reload weeks when navigating
      this.store.dispatch(WeeksActions.loadWeeks());
    }
  }

  private computeWeekDays(weekStart: string) {
    const parts = weekStart.split('-').map((p) => parseInt(p, 10));
    const d = new Date(parts[0], parts[1] - 1, parts[2]);
    const days: { label: string; date: string; displayDate: string }[] = [];
    const weekdays = ['Mo', 'Di', 'Mi', 'Do', 'Fr', 'Sa', 'So'];
    const months = ['Jan', 'Feb', 'Mär', 'Apr', 'Mai', 'Jun', 'Jul', 'Aug', 'Sep', 'Okt', 'Nov', 'Dez'];
    
    for (let i = 0; i < 7; i++) {
      const dd = new Date(d);
      dd.setDate(d.getDate() + i);
      const yyyy = dd.getFullYear();
      const mm = String(dd.getMonth() + 1).padStart(2, '0');
      const ddn = String(dd.getDate()).padStart(2, '0');
      const day = dd.getDate();
      const month = months[dd.getMonth()];
      const year = String(yyyy).slice(-2); // Letzten 2 Ziffern des Jahres
      
      days.push({ 
        label: `${weekdays[i]}`, 
        date: `${yyyy}-${mm}-${ddn}`,
        displayDate: `${day}. ${month} '${year}`
      });
    }
    return days;
  }

  ngOnDestroy(): void {
    this.realtimeService.disconnect();
    this.subs.unsubscribe();
    window.removeEventListener('mouseup', this.onMouseUpBound);
  }

  private onMouseUpBound: any;

  onCellMouseDown(date: string, hour: number, ev: MouseEvent) {
    ev.preventDefault();
    this.isSelecting = true;
    this.selectStartDate = date;
    this.selectStartHour = hour;
    this.selectEndHour = hour + 1;
  }

  onCellMouseEnter(date: string, hour: number, ev: MouseEvent) {
    if (!this.isSelecting) return;
    if (date !== this.selectStartDate) return;
    this.selectEndHour = hour + 1;
  }

  private onMouseUp(_ev: MouseEvent) {
    if (!this.isSelecting) return;
    this.isSelecting = false;
    if (!this.selectStartDate || this.selectStartHour === null || this.selectEndHour === null) return;
    const startHour = Math.min(this.selectStartHour, this.selectEndHour - 1);
    const endHour = Math.max(this.selectStartHour + 1, this.selectEndHour);
    const pad = (n: number) => String(n).padStart(2, '0');
    const startIso = `${this.selectStartDate}T${pad(startHour)}:00`;
    const endIso = `${this.selectStartDate}T${pad(endHour)}:00`;
    // open DnD modal to create focus block (prefill times)
    this.dndStart = new Date(startIso).toISOString();
    this.dndEnd = new Date(endIso).toISOString();
    this.dndOpen = true;
    // reset selection markers
    this.selectStartDate = null;
    this.selectStartHour = null;
    this.selectEndHour = null;
  }

  isCellSelected(date: string, hour: number) {
    if (!this.isSelecting || !this.selectStartDate || this.selectStartHour === null || this.selectEndHour === null) return false;
    if (date !== this.selectStartDate) return false;
    const start = Math.min(this.selectStartHour, this.selectEndHour - 1);
    const end = Math.max(this.selectStartHour + 1, this.selectEndHour);
    return hour >= start && hour < end;
  }

  openGoalModalFor(date: string) {
    this.modalEditGoal = null;
    this.modalForDate = date;
  }

  openDayPopup(date: string) {
    this.dayPopupDate = date;
    try {
      this.dayPopupReflections = (this.latestReflections || []).filter(r => (r.createdAt || '').startsWith(date));
    } catch (e) {
      this.dayPopupReflections = [];
    }
    // ensure collapsed by default
    this.expandedDayGoals.delete(date);
    this.expandedDayReflections.delete(date);
  }

  closeDayPopup() {
    this.dayPopupDate = null;
    this.dayPopupReflections = [];
  }

  toggleExpandGoals(date: string) {
    if (this.expandedDayGoals.has(date)) this.expandedDayGoals.delete(date);
    else this.expandedDayGoals.add(date);
  }

  isGoalsExpanded(date: string) {
    return this.expandedDayGoals.has(date);
  }

  toggleExpandReflections(date: string) {
    if (this.expandedDayReflections.has(date)) this.expandedDayReflections.delete(date);
    else this.expandedDayReflections.add(date);
  }

  isReflectionsExpanded(date: string) {
    return this.expandedDayReflections.has(date);
  }

  openEditGoal(id: string) {
    const g = this.goalsList.find(x => x.id === id);
    if (!g) return;
    this.modalEditGoal = { ...g };
    this.modalForDate = g.date || null;
  }

  deleteGoal(id: string) {
    try { this.store.dispatch(GoalsActions.removeGoal({ id })); } catch (e) {}
  }

  openGoalModalForBlock(focusId: string) {
    this.modalForFocusId = focusId;
  }

  closeGoalModalForBlock() {
    this.modalForFocusId = null;
  }

  closeGoalModal() {
    this.modalForDate = null;
  }

  openGlobalGoalModal() {
    this.modalPrefillStart = null;
    this.modalPrefillEnd = null;
    this.modalForDate = 'global';
  }

  onGoalSaveGlobal(data: { goal: string; startAt?: string; endAt?: string; attachTo?: any }) {
    const toIso = (s?: string) => s ? new Date(s).toISOString() : new Date().toISOString();

    // if user chose to attach to an existing focus block -> create a FocusBlock
    if (data.attachTo && data.attachTo.type === 'focus' && data.attachTo.focusId) {
      const fb = this.latestBlocks.find(b => b.id === data.attachTo.focusId);
      if (fb) {
        this.store.dispatch(FocusActions.createFocus({ goal: data.goal, startAt: fb.startAt || toIso(data.startAt), endAt: fb.endAt || toIso(data.endAt), linkedTo: fb.id } as any));
      } else {
        // fallback: create with provided times
        this.store.dispatch(FocusActions.createFocus({ goal: data.goal, startAt: toIso(data.startAt), endAt: toIso(data.endAt) }));
      }
    } else {
      // Not attaching to an existing focus.
      // - If attached to a day: persist as a day-goal locally (do NOT create a FocusBlock)
      // - If no attachTo provided (global goal): persist as a global goal (no date)
      if (data.attachTo && data.attachTo.type === 'day') {
        try {
          this.store.dispatch(GoalsActions.addGoal({ goal: { title: data.goal, date: data.attachTo.date || undefined, startAt: data.startAt ? toIso(data.startAt) : undefined, endAt: data.endAt ? toIso(data.endAt) : undefined } }));
        } catch (e) {}
      } else {
        // global goal (no specific attach) -> persist as a goal, do not create a FocusBlock
        try {
          this.store.dispatch(GoalsActions.addGoal({ goal: { title: data.goal } }));
        } catch (e) {
          // fallback: if local persistence fails for some reason, create a FocusBlock as last resort
          this.store.dispatch(FocusActions.createFocus({ goal: data.goal, startAt: toIso(data.startAt), endAt: toIso(data.endAt) }));
        }
      }
    }

    this.modalForDate = null;
    // reload focus blocks to reflect any server-side changes; day-goals are client-side only
    this.store.dispatch(FocusActions.loadFocus());
  }

  onDndSave(data: { goal: string; startAt?: string; endAt?: string; description?: string; checkupAt?: string; color?: string }) {
    const toIso = (s?: string) => s ? new Date(s).toISOString() : new Date().toISOString();
    const mainPayload = {
      goal: data.goal,
      startAt: toIso(data.startAt),
      endAt: toIso(data.endAt),
      description: data.description,
      checkupAt: data.checkupAt ? data.checkupAt : new Date().toISOString(),
      color: data.color,
    } as any;

    // create or update main focus block
    // If editing an existing block, allow update. If creating a new block, enforce "only one block per cell" rule
    if (this.dndExistingBlock && this.dndExistingBlock.id) {
      this.store.dispatch(FocusActions.updateFocus({ id: this.dndExistingBlock.id, ...mainPayload }));
    } else {
      // determine new block interval
      const newStart = mainPayload.startAt ? new Date(mainPayload.startAt) : null;
      const newEnd = mainPayload.endAt ? new Date(mainPayload.endAt) : (newStart ? new Date(newStart) : null);
      let overlap = false;
      if (newStart && newEnd) {
        for (const b of this.latestBlocks || []) {
          if (!b.startAt) continue;
          try {
            const bs = new Date(b.startAt);
            const be = b.endAt ? new Date(b.endAt) : new Date(b.startAt);
            // intervals overlap if start < other.end && end > other.start
            if (newStart < be && newEnd > bs) { overlap = true; break; }
          } catch (e) { }
        }
      }
      if (overlap) {
        // user-visible feedback: prevent creation
        try { alert('Es existiert bereits ein Fokusblock in diesem Zeitraum. Es kann nur ein Fokusblock pro Zeitfenster angelegt werden.'); } catch (e) { console.warn('overlap prevented'); }
      } else {
        this.store.dispatch(FocusActions.createFocus(mainPayload));
      }
    }

    this.dndOpen = false;
    this.dndExistingBlock = null;
    this.store.dispatch(FocusActions.loadFocus());
  }

  openFocusBlock(b: FocusBlock) {
    if (!b) return;
    this.dndExistingBlock = b;
    this.dndStart = b.startAt || null;
    this.dndEnd = b.endAt || null;
    this.dndOpen = true;
    // double-check after a short delay to detect unexpected flips
    setTimeout(() => console.log('after 100ms: dndOpen =', this.dndOpen), 120);
  }

  closeDnd() {
    this.dndOpen = false;
    this.dndExistingBlock = null;
  }

  onDndReflection(payload: { focusBlockId: string; score: number; note: string }) {
    if (!payload || !payload.focusBlockId) return;
    this.store.dispatch(RefActions.createReflection({ focusBlockId: payload.focusBlockId, score: payload.score, note: payload.note }));
    // Close the DnD popup after saving reflection
    this.closeDnd();
  }

  onGoalSaveForDate(data: { goal: string; startAt?: string; endAt?: string; attachTo?: any }, date: string) {
    const toIso = (s?: string) => s ? new Date(s).toISOString() : new Date(date).toISOString();

    if (data.attachTo && data.attachTo.type === 'focus' && data.attachTo.focusId) {
      const fb = this.latestBlocks.find(b => b.id === data.attachTo.focusId);
      if (fb) {
        this.store.dispatch(FocusActions.createFocus({ goal: data.goal, startAt: fb.startAt || toIso(data.startAt), endAt: fb.endAt || toIso(data.endAt), linkedTo: fb.id } as any));
      } else {
        this.store.dispatch(FocusActions.createFocus({ goal: data.goal, startAt: toIso(data.startAt), endAt: toIso(data.endAt) }));
      }
    } else {
      // If we're editing an existing day-goal, update it
      if (this.modalEditGoal && this.modalEditGoal.id) {
        try {
          this.store.dispatch(GoalsActions.updateGoal({ id: this.modalEditGoal.id, changes: { title: data.goal, startAt: data.startAt ? toIso(data.startAt) : undefined, endAt: data.endAt ? toIso(data.endAt) : undefined, date } }));
        } catch (e) {
          // fallback: create focus block if update fails
          this.store.dispatch(FocusActions.createFocus({ goal: data.goal, startAt: toIso(data.startAt), endAt: toIso(data.endAt) }));
        }
        this.modalEditGoal = null;
      } else {
        // attach to a day: persist as day-goal locally (do not create a focus block)
        try {
          this.store.dispatch(GoalsActions.addGoal({ goal: { title: data.goal, date: date, startAt: data.startAt ? toIso(data.startAt) : undefined, endAt: data.endAt ? toIso(data.endAt) : undefined } }));
        } catch (e) {
          // fallback to creating a focus block if persistence fails
          this.store.dispatch(FocusActions.createFocus({ goal: data.goal, startAt: toIso(data.startAt), endAt: toIso(data.endAt) }));
        }
      }
    }

    this.modalForDate = null;
    // optional: reload focus list
    this.store.dispatch(FocusActions.loadFocus());
  }

  // helper to get goals for a date
  getGoalsForDate(date: string) {
    return this.goalsList.filter(g => g.date === date && !g.attachedToFocusId);
  }

  // return the color of the first focus block in a given cell (or null)
  getCellColor(date: string, hour: number): string | null {
    try {
      const grid = this.dayGrid || {};
      const row = grid[date];
      if (!row || !row[hour] || row[hour].length === 0) return null;
      return (row[hour][0] as any).color || null;
    } catch (e) {
      return null;
    }
  }

  // (chips demo was moved to a standalone component `ChipsDemoComponent`)

  private updateGrid(blocks: FocusBlock[]) {
    // initialize grid for each day
    this.dayGrid = {};
    for (const d of this.days) {
      this.dayGrid[d.date] = Array.from({ length: 24 }, () => [] as FocusBlock[]);
    }
    if (!blocks || blocks.length === 0) return;
    for (const b of blocks) {
      if (!b.startAt) continue;
      const s = new Date(b.startAt);
      const e = b.endAt ? new Date(b.endAt) : new Date(b.startAt);
      const dateKey = `${s.getFullYear()}-${String(s.getMonth() + 1).padStart(2, '0')}-${String(s.getDate()).padStart(2, '0')}`;
      if (!this.dayGrid[dateKey]) continue;
      const startHour = s.getHours();
      // For endHour: if block ends at 11:00 exactly, it should include hour 10 (rows 10-11)
      // So we need to check minutes: if endMinute > 0, we need the full hour, otherwise we stop at endHour-1
      const endHour = e.getHours();
      const endMinutes = e.getMinutes();
      const finalEndHour = endMinutes > 0 ? endHour + 1 : endHour;
      for (let h = startHour; h < finalEndHour && h < 24; h++) {
        this.dayGrid[dateKey][h].push(b);
      }
    }
  }

  create() {
    this.store.dispatch(FocusActions.createFocus({ goal: this.goal, startAt: new Date(this.startAt).toISOString(), endAt: new Date(this.endAt).toISOString() }));
  }

  start(b: FocusBlock) { this.store.dispatch(FocusActions.startFocus({ id: b.id })); }
  finish(b: FocusBlock) { this.store.dispatch(FocusActions.finishFocus({ id: b.id })); }

  // Decide whether to use light or dark text on top of a background color
  getTextColor(color?: string | null): string {
    try {
      if (!color) return '#000';
      const c = color.trim();
      // support formats: #RRGGBB, #RGB, rgb(r,g,b)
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
        // unknown format -> default to black text
        return '#000';
      }
      // calculate luminance (perceived brightness)
      const lum = (0.2126 * (r / 255) + 0.7152 * (g / 255) + 0.0722 * (b / 255));
      return lum > 0.6 ? '#000' : '#fff';
    } catch (e) {
      return '#000';
    }
  }

  /**
   * Calculate the Monday date of the current week in YYYY-MM-DD format.
   * This is used to auto-select the current week on component load.
   */
  private getCurrentWeekStart(): string {
    const now = new Date();
    // JavaScript: Sunday=0, Monday=1, ..., Saturday=6
    // We want Monday = start of week
    const day = now.getDay();
    const diff = day === 0 ? 6 : day - 1;  // diff from Monday
    const monday = new Date(now);
    monday.setDate(now.getDate() - diff);
    
    const yyyy = monday.getFullYear();
    const mm = String(monday.getMonth() + 1).padStart(2, '0');
    const dd = String(monday.getDate()).padStart(2, '0');
    return `${yyyy}-${mm}-${dd}`;
  }
}
