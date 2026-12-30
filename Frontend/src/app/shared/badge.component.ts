import { Component, computed, input } from '@angular/core';
import { LabelPipe } from './label.pipe';

const TONES: Record<string, string> = {
  RESOLVED: 'good', COMPLETED: 'good', AVAILABLE: 'good', ACTIVE: 'good', PRESENT: 'good', APPROVED: 'good', GOOD: 'good',
  ENOUGH: 'good', COMPLETED_ON_TIME: 'good',
  REJECTED: 'bad', CRITICAL: 'bad', OUT_OF_SERVICE: 'bad', TERMINATED: 'bad', SUSPENDED: 'bad', ABSENT: 'bad',
  LOW_STOCK: 'bad',
  SUBMITTED: 'wait', PENDING_ASSIGNMENT: 'wait', PENDING_RESOURCES: 'wait', PENDING_VERIFICATION: 'wait',
  HIGH: 'wait', MAINTENANCE: 'wait', ON_LEAVE: 'wait', LATE: 'wait', PENDING: 'wait', DAMAGED: 'wait',
  COMPLETED_LATE: 'wait',
};

@Component({
  selector: 'app-badge',
  standalone: true,
  imports: [LabelPipe],
  template: `<span [class]="'badge ' + tone()">{{ value() | label }}</span>`,
})
export class BadgeComponent {
  readonly value = input.required<string>();
  readonly tone = computed(() => TONES[this.value()] ?? '');
}
