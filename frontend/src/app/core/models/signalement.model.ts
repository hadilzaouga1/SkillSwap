export interface Signalement {
  id: number;
  reporterId: number;
  targetType: string;
  targetId: number;
  reason: string;
  details?: string;
  status: string;
  handledBy?: number;
  decisionNote?: string;
}

export interface DecisionRequest {
  decision: string;
  note: string;
}