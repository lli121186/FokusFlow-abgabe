import { Component, inject, ViewEncapsulation } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { TranslateModule } from '@ngx-translate/core';
import { Store } from '@ngrx/store';
import * as AnalyticsActions from '../../store/analytics/analytics.actions';
import * as AnalyticsSelectors from '../../store/analytics/analytics.selectors';

@Component({
  standalone: true,
  selector: 'app-analytics',
  imports: [CommonModule, FormsModule, TranslateModule],
  templateUrl: './analytics.component.html',
  styleUrls: ['./analytics.component.scss'],
  encapsulation: ViewEncapsulation.None
})
export class AnalyticsComponent {
  private store = inject(Store);
  from = new Date(Date.now() - 7 * 86400 * 1000).toISOString().slice(0, 10);
  to = new Date().toISOString().slice(0, 10);
  data$ = this.store.select(AnalyticsSelectors.selectAnalyticsData);

  load() {
    this.store.dispatch(AnalyticsActions.loadAnalytics({ from: this.from, to: this.to }));
  }
}
