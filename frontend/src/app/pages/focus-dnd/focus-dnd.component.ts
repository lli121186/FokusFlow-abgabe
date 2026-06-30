import { Component, EventEmitter, Output, Input, SimpleChanges, OnChanges, inject, ViewChild, ElementRef } from '@angular/core';
import { ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { TranslateModule } from '@ngx-translate/core';
import { Store } from '@ngrx/store';
import * as RefSelectors from '../../store/reflections/reflections.selectors';
import { Reflection, formatDateTimeGerman } from '../../shared/types';
import { firstValueFrom } from 'rxjs';

@Component({
  standalone: true,
  selector: 'app-focus-dnd',
  imports: [CommonModule, FormsModule, TranslateModule],
  templateUrl: './focus-dnd.component.html',
  styleUrls: ['./focus-dnd.component.scss']
})
export class FocusDndComponent implements OnChanges {
  @Input() startAt?: string | null;
  @Input() endAt?: string | null;
  @Input() existingBlock?: any | null;
  @Output() save = new EventEmitter<{ goal: string; startAt?: string; endAt?: string; description?: string; checkupAt?: string; color?: string }>();
  @Output() addReflection = new EventEmitter<{ focusBlockId: string; score: number; note: string }>();
  @Output() closeModal = new EventEmitter<void>();

  goal = '';
  startAtField = '';
  endAtField = '';
  description = '';
  checkupAtField = '';
  extraGoals: { title: string; description?: string }[] = [];
  color = '#60a5fa';

  // reflection inputs
  refScore = 0;
  refNote = '';

  // reflections from store
  private store = inject(Store);
  reflections$ = this.store.select(RefSelectors.selectAllReflections);

  // date + time parts for dropdowns
  startDateField = '';
  startHour: number | null = null;
  startMinute: number | null = null;
  endDateField = '';
  endHour: number | null = null;
  endMinute: number | null = null;
  checkupDateField = '';
  checkupHour: number | null = null;
  checkupMinute: number | null = null;

  hours: number[] = Array.from({ length: 24 }, (_, i) => i);
  minutes: number[] = [0, 15, 30, 45];
  // preset palette for quick color selection
  presetColors = ['#60a5fa', '#f97316', '#34d399', '#f472b6', '#f59e0b', '#a78bfa', '#ef4444', '#10b981'];

  @ViewChild('descriptionTextarea') private descriptionTextarea?: ElementRef<HTMLTextAreaElement>;

  // Helper for German date-time formatting
  formatDateTime = formatDateTimeGerman;

  private cdr = inject(ChangeDetectorRef);

  openDatePicker(el?: HTMLInputElement | null) {
    if (!el) return;
    try {
      // some browsers support showPicker()
      const anyEl: any = el as any;
      if (anyEl.showPicker) { anyEl.showPicker(); return; }
    } catch (e) {}
    // fallback: focus the input which usually opens native picker
    try { el.focus(); } catch (e) {}
  }

  ngOnChanges(changes: SimpleChanges) {
    if (changes['startAt'] && this.startAt) this.parseIsoToParts(this.startAt, 'start');
    if (changes['endAt'] && this.endAt) this.parseIsoToParts(this.endAt, 'end');
    if (changes['existingBlock'] && this.existingBlock) {
      const b = this.existingBlock;
      this.goal = b.goal || '';
      this.parseIsoToParts(b.startAt, 'start');
      this.parseIsoToParts(b.endAt, 'end');
      this.description = (b as any).description || '';
      // ensure textarea value is updated even if change-detection/timing caused a mismatch
      try {
        setTimeout(() => {
          try {
            if (this.descriptionTextarea && this.descriptionTextarea.nativeElement) {
              this.descriptionTextarea.nativeElement.value = this.description || '';
            }
            this.cdr.detectChanges();
          } catch (e) {}
        }, 0);
      } catch (e) {}
      this.parseIsoToCheckup((b as any).checkupAt);
      this.color = (b as any).color || this.color;

      // If there are existing reflections for this block, prefill the latest one into the reflection fields
      firstValueFrom(this.reflections$)
        .then((refs: Reflection[]) => {
          if (!refs || !Array.isArray(refs)) return;
          const forBlock = refs.filter(r => r.focusBlockId === b.id);
          if (!forBlock || forBlock.length === 0) return;
          // pick the most recent by createdAt (ISO string)
          forBlock.sort((a, z) => {
            const ta = a.createdAt ? new Date(a.createdAt).getTime() : 0;
            const tz = z.createdAt ? new Date(z.createdAt).getTime() : 0;
            return tz - ta;
          });
          const latest = forBlock[0];
          this.refNote = latest.note || '';
          this.refScore = latest.score ?? this.refScore;
        })
        .catch(() => {});
    }
  }

  private toLocalDateTime(iso?: string) {
    if (!iso) return '';
    const d = new Date(iso);
    // produce a value for datetime-local: YYYY-MM-DDTHH:MM
    const yyyy = d.getFullYear();
    const mm = String(d.getMonth() + 1).padStart(2, '0');
    const dd = String(d.getDate()).padStart(2, '0');
    const hh = String(d.getHours()).padStart(2, '0');
    const min = String(d.getMinutes()).padStart(2, '0');
    return `${yyyy}-${mm}-${dd}T${hh}:${min}`;
  }

  submit() {
    if (!this.goal) return;
    const startIso = this.combineDateTime(this.startDateField, this.startHour, this.startMinute);
    const endIso = this.combineDateTime(this.endDateField, this.endHour, this.endMinute);
    let checkupIso: string | undefined;
    if (this.checkupDateField) {
      const checkupLocal = this.combineDateTime(this.checkupDateField, this.checkupHour, this.checkupMinute);
      checkupIso = checkupLocal ? new Date(checkupLocal).toISOString() : undefined;
    }

    // Merge extra goals into description so they are actually persisted
    let finalDescription = this.description || '';
    const filledExtraGoals = (this.extraGoals || []).filter(g => g.title?.trim());
    if (filledExtraGoals.length > 0) {
      const lines = filledExtraGoals
        .map(g => `- ${g.title.trim()}${g.description?.trim() ? ': ' + g.description.trim() : ''}`)
        .join('\n');
      finalDescription = finalDescription
        ? `${finalDescription}\n\nWeitere Ziele:\n${lines}`
        : `Weitere Ziele:\n${lines}`;
    }

    const payload: any = {
      goal: this.goal,
      startAt: startIso,
      endAt: endIso,
      description: finalDescription || undefined,
      checkupAt: checkupIso,
      color: this.color || undefined,
    };
    this.save.emit(payload);
  }

  submitReflection() {
    if (!this.existingBlock || !this.existingBlock.id) return;
    const payload = { focusBlockId: this.existingBlock.id, score: this.refScore, note: this.refNote };
    this.addReflection.emit(payload);
  }

  reflectionsForBlock(reflections?: Reflection[] | null): Reflection[] {
    if (!this.existingBlock || !this.existingBlock.id) return [];
    if (!reflections || !Array.isArray(reflections)) return [];
    return reflections.filter(r => r.focusBlockId === this.existingBlock.id);
  }

  private parseIsoToParts(iso?: string | null, which: 'start' | 'end' = 'start') {
    if (!iso) return;
    try {
      const d = new Date(iso);
      const date = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
      const h = d.getHours();
      const m = d.getMinutes();
      if (which === 'start') {
        this.startDateField = date;
        this.startHour = h;
        this.startMinute = m;
        // keep checkup date in sync with start date by default
        this.checkupDateField = date;
      } else {
        this.endDateField = date;
        this.endHour = h;
        this.endMinute = m;
      }
    } catch (e) {}
  }

  onStartDateChange(date?: string | null) {
    this.startDateField = date || '';
    // always set checkup date to match start date
    this.checkupDateField = date || '';
  }

  private parseIsoToCheckup(iso?: string | null) {
    if (!iso) return;
    try {
      const d = new Date(iso);
      this.checkupDateField = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
      this.checkupHour = d.getHours();
      this.checkupMinute = d.getMinutes();
    } catch (e) {}
  }

  private combineDateTime(date?: string, hour?: number | null, minute?: number | null) {
    if (!date) return undefined;
    const hh = (hour ?? 0).toString().padStart(2, '0');
    const mm = (minute ?? 0).toString().padStart(2, '0');
    return new Date(`${date}T${hh}:${mm}:00`).toISOString();
  }

  close() { this.closeModal.emit(); }

  onDeleteClick() {
    if (!this.existingBlock || !this.existingBlock.id) return;
    const ok = confirm('Delete this focus block?');
    if (!ok) return;
    this.store.dispatch({ type: '[Focus] Delete', id: this.existingBlock.id } as any);
    this.closeModal.emit();
  }
}
