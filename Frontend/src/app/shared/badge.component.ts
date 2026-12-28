import { Component, computed, input } from '@angular/core';
import { LabelPipe } from './label.pipe';

const TONES: Record<string, string> = {
  RESOLVED: 'good', COMPLETED: 'good', AVAILABLE: 'good', ACTIVE: 'good',
  REJECTED: 'bad', CRITICAL: 'bad', OUT_OF_SERVICE: 'bad', TERMINATED: 'bad', SUSPENDED: 'bad',
  SUBMITTED: 'wait', PENDING_ASSIGNMENT: 'wait', PENDING_RESOURCES: 'wait', PENDING_VERIFICATION: 'wait',
  HIGH: 'wait', MAINTENANCE: 'wait', ON_LEAVE: 'wait',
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
