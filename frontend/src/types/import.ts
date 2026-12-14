export type ImportType = "organization" | "users";

export type ImportStatus = "NEW" | "UPDATE" | "UNCHANGED" | "ERROR";

export interface ImportRowResult {
  /** Linha no arquivo (o cabeçalho é a linha 1). */
  line: number;
  status: ImportStatus;
  message: string | null;
  values: Record<string, string>;
}

export interface ImportSummary {
  total: number;
  created: number;
  updated: number;
  unchanged: number;
  errors: number;
}

export interface ImportPreview {
  columns: string[];
  rows: ImportRowResult[];
  summary: ImportSummary;
}

export interface OrganizationImportResult {
  directoratesCreated: number;
  schoolsCreated: number;
}

export interface UserImportResult {
  created: number;
  updated: number;
  emailsQueued: number;
  estimatedDays: number;
}
