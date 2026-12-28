import { DatePipe } from '@angular/common';
import { Component, input } from '@angular/core';
import { Employee } from '../../core/api/models';
import { LabelPipe } from '../../shared/label.pipe';

@Component({
  selector: 'app-employee-card',
  standalone: true,
  imports: [DatePipe, LabelPipe],
  template: `
    <section class="card wide">
      <h2>{{ employee().firstName }} {{ employee().lastName }}</h2>
      <p>{{ employee().email }}{{ employee().phone ? ' · ' + employee().phone : '' }} ·
        hired {{ employee().hireDate | date: 'd MMM y' }}</p>
      <div class="columns">
        <div>
          <h3>Specialties</h3>
          <ul>
            @for (s of employee().specialties; track s.specialtyId) {
              <li>{{ s.name }}: {{ s.experienceLevel | label }}{{ s.certified ? ', certified' : '' }}</li>
            } @empty { <li>None yet</li> }
          </ul>
        </div>
        <div>
          <h3>Working hours</h3>
          <ul>
            @for (d of employee().schedules; track d.workingDay) {
              <li>{{ d.workingDay | label }}: {{ d.startTime.slice(0, 5) }} to {{ d.endTime.slice(0, 5) }}</li>
            } @empty { <li>None yet, so this person is never suggested for a task</li> }
          </ul>
        </div>
      </div>
    </section>
  `,
})
export class EmployeeCardComponent {
  readonly employee = input.required<Employee>();
}
