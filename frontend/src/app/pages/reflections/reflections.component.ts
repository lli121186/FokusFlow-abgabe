import { Component, OnInit, ViewEncapsulation, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { TranslateModule } from '@ngx-translate/core';
import { Reflection, formatDateGerman, formatDateTimeGerman } from '../../shared/types';
import { Store } from '@ngrx/store';
import * as RefActions from '../../store/reflections/reflections.actions';
import * as RefSelectors from '../../store/reflections/reflections.selectors';
import * as FocusSelectors from '../../store/focus/focus.selectors';
import * as FocusActions from '../../store/focus/focus.actions';

@Component({
  standalone: true,
  selector: 'app-reflections',
  imports: [CommonModule, FormsModule, TranslateModule],
  templateUrl: './reflections.component.html',
  styleUrls: ['./reflections.component.scss'],
  encapsulation: ViewEncapsulation.None
})
export class ReflectionsComponent implements OnInit {
  private store = inject(Store);
  reflections$ = this.store.select(RefSelectors.selectAllReflections);
  blocks$ = this.store.select(FocusSelectors.selectFocusBlocks);
  focusBlockId = '';
  // Default score for newly created reflections should be 0
  score = 0;
  note = '';
  selectedDate = '';
  dayBlocks$ = this.store.select(FocusSelectors.selectFocusBlocks);

  ngOnInit() {
    this.store.dispatch(FocusActions.loadFocus());
    this.store.dispatch(RefActions.loadReflections());
    // default to today (YYYY-MM-DD)
    const d = new Date();
    const yyyy = d.getFullYear();
    const mm = String(d.getMonth() + 1).padStart(2, '0');
    const dd = String(d.getDate()).padStart(2, '0');
    this.selectedDate = `${yyyy}-${mm}-${dd}`;
    // create derived observable for blocks on selected date
    this.dayBlocks$ = this.store.select(FocusSelectors.selectFocusBlocks).pipe(
      // lazy map to keep template reactive
      // filter blocks whose startAt date (YYYY-MM-DD) equals selectedDate
      // we'll compute in template via helper when needed
    );
  }

  // helper used in template: extract date part YYYY-MM-DD from ISO
  dateKey(iso?: string | null) {
    if (!iso) return '';
    try {
      // If the string looks like an ISO timestamp, prefer the direct YYYY-MM-DD prefix
      if (typeof iso === 'string' && iso.length >= 10 && iso[4] === '-') {
        return iso.substring(0, 10);
      }
      const d = new Date(iso);
      const yyyy = d.getFullYear();
      const mm = String(d.getMonth() + 1).padStart(2, '0');
      const dd = String(d.getDate()).padStart(2, '0');
      return `${yyyy}-${mm}-${dd}`;
    } catch (error) {
      console.warn('format date failed', error);
      return '';
    }
  }

  // Format date in German format (DD.MM.YYYY)
  formatDateGerman = formatDateGerman;

  // Format date-time in German format (DD.MM.YYYY HH:mm)
  formatDateTime = formatDateTimeGerman;

  // extract goals array from block (accept string or array)
  blockGoals(block: any) {
    if (!block) return [];
    if (Array.isArray(block.goals)) return block.goals.filter((g:any)=>g);
    if (typeof block.goals === 'string' && block.goals.trim()) return block.goals.split(',').map((s:string)=>s.trim()).filter((s:string)=>s.length>0);
    // fallback: include main goal as single-item list
    if (block.goal) return [block.goal];
    return [];
  }

  // return true if reflections array contains at least one entry for selectedDate
  hasReflectionsForSelectedDate(reflections?: Reflection[] | null): boolean {
    if (!reflections || !Array.isArray(reflections) || !this.selectedDate) return false;
    return reflections.some(r => this.dateKey(r.createdAt) === this.selectedDate);
  }

  // helper to return filtered reflections for the currently selected date
  reflectionsForSelectedDate(reflections?: Reflection[] | null): Reflection[] {
    if (!reflections || !Array.isArray(reflections) || !this.selectedDate) return [];
    return reflections.filter(r => this.dateKey(r.createdAt) === this.selectedDate);
  }

  create() {
    // When creating a reflection from the reflections page, default the score to 0
    this.store.dispatch(RefActions.createReflection({ focusBlockId: this.focusBlockId, score: 0, note: this.note }));
    this.note = '';
  }
}
