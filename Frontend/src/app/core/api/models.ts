export interface Page<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
}

export const CATEGORIES = [
  'ILLEGAL_DUMPING', 'OVERFLOWING_BIN', 'DAMAGED_TREE', 'ROAD_DAMAGE', 'STREET_CLEANING', 'WATER_LEAK', 'OTHER',
];
export const PRIORITIES = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];
export const COMPLAINT_STATUSES = [
  'SUBMITTED', 'UNDER_REVIEW', 'VALIDATED', 'REJECTED', 'ASSIGNED', 'IN_PROGRESS', 'RESOLVED',
];
export const TASK_STATUSES = [
  'PENDING_ASSIGNMENT', 'PENDING_RESOURCES', 'ASSIGNED', 'IN_PROGRESS', 'PENDING_VERIFICATION', 'COMPLETED',
];

export interface HistoryEntry {
  newStatus: string;
  comment: string | null;
  changedAt: string;
}

export interface Complaint {
  id: number;
  cityName: string;
  category: string;
  title: string;
  priority: string;
  status: string;
  createdAt: string;
}

export interface ComplaintDetail extends Omit<Complaint, 'cityName'> {
  city: { id: number; name: string };
  description: string;
  latitude: number;
  longitude: number;
  attachments: { id: number; fileUrl: string }[];
  history: HistoryEntry[];
}

export interface ResourceChoice {
  resourceType: 'VEHICLE' | 'EQUIPMENT';
  resourceId: number;
  quantity: number;
}

export interface Task {
  id: number;
  complaintId: number;
  title: string;
  operationType: string;
  priority: string;
  deadline: string;
  status: string;
  employeeId: number | null;
}

export interface TaskDetail extends Omit<Task, 'employeeId'> {
  cityId: number;
  description: string;
  latitude: number | null;
  longitude: number | null;
  startDate: string | null;
  assignment: { employeeId: number } | null;
  resources: ResourceChoice[];
  evidence: { id: number; fileUrl: string; evidenceType: string; uploadedAt: string }[];
  history: HistoryEntry[];
}

export interface Employee {
  id: number;
  firstName: string;
  lastName: string;
  email: string;
  phone: string | null;
  hireDate: string;
  employmentStatus: string;
  accountLinked: boolean;
  specialties: { specialtyId: number; name: string; experienceLevel: string; certified: boolean }[];
  schedules: { workingDay: string; startTime: string; endTime: string; breakDuration: number }[];
}

export interface Specialty {
  id: number;
  name: string;
}

export interface Vehicle {
  id: number;
  registrationNumber: string;
  type: string;
  brand: string;
  model: string;
  capacity: number | null;
  status: string;
  freeForPeriod?: boolean;
}

export interface Equipment {
  id: number;
  name: string;
  category: string;
  quantity: number;
  condition: string;
  freeForPeriod?: number;
}

export interface Candidate {
  employeeId: number;
  employeeName: string;
  rank: number;
  totalScore: number;
  explanation: string;
}

export interface Recommendation {
  recommendationId: string;
  candidates: Candidate[];
  warning: string | null;
}

export interface ModelVersion {
  version: string;
  description: string;
  weights: Record<string, number>;
  active: boolean;
}
