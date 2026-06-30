import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';

@Component({
  standalone: true,
  selector: 'app-chips-demo',
  imports: [CommonModule],
  template: `
    <div class="page-section">
      <div class="section-title">Weitere Ziele — Demo</div>
      <div class="field">
        <div class="chip-row" [class.dragover]="chipRowDragOver" (dragover)="$event.preventDefault(); onChipRowDragOver($event)" (dragleave)="onChipRowDragLeave($event)" (drop)="onChipRowDrop($event)">
          <button *ngFor="let c of chips" type="button" class="chip" [ngClass]="{ 'chip--active': c.active, 'pop': c.pop }" (click)="toggleChip(c)" tabindex="0">{{ c.title }}</button>
          <button type="button" class="chip chip--ghost" draggable="true" (dragstart)="onChipDragStart($event, null)" (dragend)="onChipDragEnd($event, null)" (keydown)="onSourceKeyDown($event)">+ Weiteres Ziel hinzufügen</button>
        </div>
        <p class="hint">Ziehe das <em>+ Weiteres Ziel hinzufügen</em>-Element in die Zeile, um ein neues Ziel zu erstellen oder fokussiere es und drücke Enter/Space.</p>
      </div>
    </div>
  `,
  styles: [
    `
    .chip-row { display:flex; flex-wrap:wrap; gap:6px; padding:4px; border-radius:8px; transition:box-shadow .16s, transform .16s, border .16s; }
    .chip-row.dragover { box-shadow:0 6px 20px rgba(37,99,235,0.06); transform:translateY(-2px); border:1px dashed rgba(37,99,235,0.08); }
    .chip { border-radius:999px; border:1px solid #e6e6e6; padding:4px 10px; font-size:0.88rem; background:#fbfdff; cursor:pointer; display:inline-flex; align-items:center; gap:6px; transition:transform .12s, box-shadow .12s; }
    .chip:hover { transform:translateY(-1px); }
    .chip--active { background:#2563eb; color:#fff; border-color:#2563eb; box-shadow:0 6px 18px rgba(37,99,235,0.12); }
    .chip--ghost { background:#eef6ff; border-style:dashed; border-color:#dbeafe; color:#274c77; }
    .chip.pop { animation: chip-pop 320ms cubic-bezier(.2,.9,.3,1); }
    @keyframes chip-pop { 0%{ transform:scale(0.7); opacity:0 } 60%{ transform:scale(1.04); opacity:1 } 100%{ transform:scale(1) } }
    `
  ]
})
export class ChipsDemoComponent {
  chips: { id: string; title: string; active?: boolean; pop?: boolean }[] = [
    { id: 'c1', title: 'Ziel 1', active: true },
    { id: 'c2', title: 'Ziel 2' },
    { id: 'c3', title: 'Ziel 3' }
  ];

  chipRowDragOver = false;

  createChip(title?: string) {
    const t = title || 'Neues Ziel';
    const chip = { id: 'c' + Date.now(), title: t, active: false, pop: true };
    this.chips.push(chip);
    setTimeout(() => chip.pop = false, 380);
  }

  toggleChip(c: any) { c.active = !c.active; }

  onChipDragStart(e: DragEvent, chip: any | null) {
    const label = chip && chip.title ? chip.title : 'Neues Ziel';
    try { e.dataTransfer?.setData('text/plain', label); } catch (err) {}
    if (e.dataTransfer) e.dataTransfer.effectAllowed = 'copy';
    if (chip) (chip as any).dragging = true;
  }

  onChipDragEnd(_e: DragEvent, chip: any | null) { if (chip) (chip as any).dragging = false; }

  onChipRowDragOver(e: DragEvent) { e.preventDefault(); if (e.dataTransfer) e.dataTransfer.dropEffect = 'copy'; this.chipRowDragOver = true; }
  onChipRowDragLeave(_e: DragEvent) { this.chipRowDragOver = false; }
  onChipRowDrop(e: DragEvent) { e.preventDefault(); this.chipRowDragOver = false; const text = (e.dataTransfer && e.dataTransfer.getData('text/plain')) || 'Neues Ziel'; this.createChip(text); }

  onSourceKeyDown(e: KeyboardEvent) { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); this.createChip('Neues Ziel'); } }
}
