import { Pipe, PipeTransform } from '@angular/core';

const LABELS: Record<string, string> = {
  PENDING_ASSIGNMENT: 'To assign',
  PENDING_RESOURCES: 'Waiting for resources',
  PENDING_VERIFICATION: 'To verify',
  BEFORE_PHOTO: 'Before',
  AFTER_PHOTO: 'After',
};

/** OVERFLOWING_BIN becomes "Overflowing bin". */
@Pipe({ name: 'label', standalone: true })
export class LabelPipe implements PipeTransform {
  transform(value: string): string {
    return LABELS[value] ?? value.charAt(0).toUpperCase() + value.slice(1).toLowerCase().replaceAll('_', ' ');
  }
}
