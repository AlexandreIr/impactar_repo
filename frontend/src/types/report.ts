export interface ReportFilter {
  directorateId: string | null;
  schoolId: string | null;
  trailId: string | null;
}

export interface Dashboard {
  users: {
    total: number;
    loggedInLast30Days: number;
    neverLoggedIn: number;
    welcomeQueued: number;
  };
  trails: TrailStats[];
  /** Emitidos no período escolhido. */
  certificates: { courses: number; trails: number };
}

/** enrolled = notStarted + inProgress + late + completed. */
export interface TrailStats {
  id: string;
  title: string;
  enrolled: number;
  /** Receberam a trilha do admin. */
  assigned: number;
  notStarted: number;
  inProgress: number;
  late: number;
  completed: number;
}
