import { Component, EventEmitter, Output, Input, OnChanges, SimpleChanges } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { TranslateModule } from '@ngx-translate/core';
import { formatDateGerman } from '../../shared/types';

@Component({
  standalone: true,
  selector: 'app-goal-modal',
  imports: [CommonModule, FormsModule, TranslateModule],
  templateUrl: './goal-modal.component.html',
  styleUrls: ['./goal-modal.component.scss']
})
export class GoalModalComponent implements OnChanges {
  @Output() save = new EventEmitter<{ goal: string; startAt?: string; endAt?: string; attachTo?: any }>();
  @Output() closeModal = new EventEmitter<void>();

  @Input() startAt?: string | null;
  @Input() endAt?: string | null;
  @Input() initialGoal?: string | null;
  // optional: when the modal is opened for a specific date (from the grid)
  @Input() date?: string | null;
  // optional: list of existing focus blocks to allow attaching goals to them
  @Input() blocks?: unknown[] | null;
  // optional: when opened directly from a focus block, preselect that block id
  @Input() attachFocusId?: string | null;

  goal = '';
  // date + time parts for dropdowns
  startDateField = '';
  startHour: number | null = null;
  startMinute: number | null = null;
  endDateField = '';
  endHour: number | null = null;
  endMinute: number | null = null;

  // attachment controls
  attachType: 'day' | 'focus' = 'day';
  selectedFocusBlockId: string | null = null;

  hours: number[] = Array.from({ length: 24 }, (_, i) => i);
  minutes: number[] = [0, 15, 30, 45];
  
  // Helper for German date formatting
  formatDate = formatDateGerman;

  ngOnChanges(changes: SimpleChanges) {
    if (changes['startAt'] && this.startAt) this.parseIsoToParts(this.startAt, true);
    if (changes['endAt'] && this.endAt) this.parseIsoToParts(this.endAt, false);
    if (changes['initialGoal'] && this.initialGoal) this.goal = this.initialGoal || '';
    if (changes['date'] && this.date) {
      // prefill the date field when modal opened for a day
      this.startDateField = this.date || '';
      this.endDateField = this.date || '';
      this.attachType = 'day';
    }
    if (changes['attachFocusId'] && this.attachFocusId) {
      // if opened from a focus block, prefer that
      this.attachType = 'focus';
      this.selectedFocusBlockId = this.attachFocusId || null;
    }
  }

  submit(): void {
    if (!this.goal) return;
    // enforce attachment: either to a day (has date) or to a focus block
    if (this.attachType === 'focus') {
      if (!this.selectedFocusBlockId) return; // don't submit without a chosen block
      // emit intent to attach to an existing focus block
      this.save.emit({ goal: this.goal, attachTo: { type: 'focus', focusId: this.selectedFocusBlockId } });
      return;
    }

    // For day attachments we normally emit the selected dates (no times).
    // If the modal was opened from the calendar (`date` is provided), emit only the single date (startAt).
    const startIso = this.startDateField ? new Date(`${this.startDateField}T00:00:00`).toISOString() : undefined;
    if (this.date) {
      // modal opened for a specific calendar day — only send that date
      this.save.emit({ goal: this.goal, startAt: startIso || undefined, attachTo: { type: 'day', date: this.startDateField || undefined } });
      return;
    }

    // fallback: when not opened from calendar, allow optional end date
    const endIso = this.endDateField ? new Date(`${this.endDateField}T23:59:59`).toISOString() : undefined;
    this.save.emit({ goal: this.goal, startAt: startIso || undefined, endAt: endIso || undefined, attachTo: { type: 'day', date: this.startDateField || undefined } });
  }

  private parseIsoToParts(iso?: string | null, isStart = true) {
    if (!iso) return;
    try {
      const d = new Date(iso);
      const date = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
      const h = d.getHours();
      const m = d.getMinutes();
      if (isStart) {
        this.startDateField = date;
        this.startHour = h;
        this.startMinute = m;
      } else {
        this.endDateField = date;
        this.endHour = h;
        this.endMinute = m;
      }
    } catch (error) {
      console.warn('parse end date/time failed', error);
    }
  }

  private combineDateTime(date?: string, hour?: number | null, minute?: number | null) {
    if (!date) return undefined;
    const hh = (hour ?? 0).toString().padStart(2, '0');
    const mm = (minute ?? 0).toString().padStart(2, '0');
    // produce ISO local representation
    return new Date(`${date}T${hh}:${mm}:00`).toISOString();
  }

  close() { this.closeModal.emit(); }
}
