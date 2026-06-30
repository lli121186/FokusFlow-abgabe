import { Injectable } from '@angular/core';

export interface WeekEntry {
  title: string;
  weekStart: string; // ISO date YYYY-MM-DD of week's Monday
  displayDate: string; // Formatiertes Datum wie "8. Dez '25 – 14. Dez '25"
}

@Injectable({ providedIn: 'root' })
export class WeekService {
  constructor() {}

  getWeeks(monthsAhead = 1, monthsBack = 1): Promise<WeekEntry[]> {
    // returns previous weeks, current week and future weeks
    const now = new Date();
    const weeks: WeekEntry[] = [];
    const months = ['Jan', 'Feb', 'Mär', 'Apr', 'Mai', 'Jun', 'Jul', 'Aug', 'Sep', 'Okt', 'Nov', 'Dez'];

    // get current week's Monday
    const day = now.getDay();
    const diff = (day + 6) % 7;
    const monday = new Date(now);
    monday.setDate(now.getDate() - diff);

    // calculate weeks back and ahead
    const weeksBack = Math.max(4 * monthsBack, 1);
    const weeksAhead = Math.max(4 * monthsAhead, 4);
    const totalWeeks = weeksBack + weeksAhead;

    // start from the earliest week (going back)
    const startDate = new Date(monday);
    startDate.setDate(monday.getDate() - weeksBack * 7);

    for (let i = 0; i < totalWeeks; i++) {
      const m = new Date(startDate);
      m.setDate(startDate.getDate() + i * 7);
      const yyyy = m.getFullYear();
      const mm = String(m.getMonth() + 1).padStart(2, '0');
      const dd = String(m.getDate()).padStart(2, '0');
      const weekStart = `${yyyy}-${mm}-${dd}`;
      
      // Calculate end date (Sunday)
      const endDate = new Date(m);
      endDate.setDate(m.getDate() + 6);
      const endDay = endDate.getDate();
      const endMonth = months[endDate.getMonth()];
      const endYear = String(endDate.getFullYear()).slice(-2);
      
      // Format display date
      const startDay = m.getDate();
      const startMonth = months[m.getMonth()];
      const startYear = String(yyyy).slice(-2);
      const displayDate = `${startDay}. ${startMonth} '${startYear} – ${endDay}. ${endMonth} '${endYear}`;
      
      const weekNumber = this.getWeekNumber(m);
      weeks.push({ title: `Woche ${weekNumber}`, weekStart, displayDate });
    }
    return Promise.resolve(weeks);
  }

  // ISO week number
  private getWeekNumber(d: Date) {
    const date = new Date(Date.UTC(d.getFullYear(), d.getMonth(), d.getDate()));
    const dayNum = date.getUTCDay() || 7;
    date.setUTCDate(date.getUTCDate() + 4 - dayNum);
    const yearStart = new Date(Date.UTC(date.getUTCFullYear(), 0, 1));
    return Math.ceil((((date.getTime() - yearStart.getTime()) / 86400000) + 1) / 7);
  }
}
