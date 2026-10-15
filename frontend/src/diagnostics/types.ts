export type Severity = 'ERROR' | 'WARNING' | 'POTENTIAL_ISSUE' | 'INFO';
export type Confidence = 'LOW' | 'MEDIUM' | 'HIGH';

export interface Diagnostic {
  line: number;
  column: number;
  severity: Severity;
  message: string;
  detail?: string;
  explanation?: string;
  /** Set for static-analysis findings (compiler diagnostics have no rule). */
  rule?: string;
  confidence?: Confidence;
}

export interface RuntimeError {
  exceptionType: string;
  message?: string;
  line?: number;
  stackTrace: string;
  explanation: string;
}