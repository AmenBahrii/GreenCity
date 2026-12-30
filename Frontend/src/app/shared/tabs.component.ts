import { Component, input } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';

const TABS = {
  hr: [
    ['', 'Employees'], ['/attendance', 'Attendance'], ['/leave', 'Leave'], ['/overtime', 'Overtime'],
  ],
  resources: [
    ['', 'Vehicles and equipment'], ['/bins', 'Bins'], ['/stock', 'Stock'], ['/maintenance', 'Maintenance'],
    ['/indicators', 'Indicators'],
  ],
};

/** The pages of one area. */
@Component({
  selector: 'app-tabs',
  standalone: true,
  imports: [RouterLink, RouterLinkActive],
  template: `
    <nav class="tabs" [attr.aria-label]="area() === 'hr' ? 'Human resources' : 'Resources'">
      @for (tab of tabs[area()]; track tab[0]) {
        <a [routerLink]="'/' + area() + tab[0]" routerLinkActive="active" ariaCurrentWhenActive="page"
          [routerLinkActiveOptions]="{ exact: true }">{{ tab[0] === '' && first() ? first() : tab[1] }}</a>
      }
    </nav>
  `,
})
export class TabsComponent {
  readonly area = input.required<keyof typeof TABS>();
  /** Another name for the first page, for a role that sees something else there. */
  readonly first = input('');
  readonly tabs = TABS;
}
