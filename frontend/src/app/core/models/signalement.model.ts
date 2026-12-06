
export type CibleSignalement =
  | 'SKILL'
  | 'USER'
  | 'EXCHANGE'
  | 'REVIEW'
  | 'COMPETENCE'
  | 'ECHANGE';

export type MotifSignalement =
  | 'SPAM'
  | 'INAPPROPRIATE'
  | 'NO_SHOW'
  | 'MISLEADING'
  | 'OTHER';

export type StatutSignalement =
  | 'PENDING'
  | 'RESOLVED_WARNED'
  | 'RESOLVED_ACTION'
  | 'DISMISSED';

export interface Signalement {
  id: number;
  reporterId: number;
  targetType: CibleSignalement;
  targetId: number;
  targetLabel: string | null;
  reportType: MotifSignalement;
  reason: string;
  details: string | null;
  status: StatutSignalement;
  handledBy: number | null;
  moderatorNote: string | null;
  decisionNote?: string;
  createdAt: string;
  handledAt: string | null;
}

export interface CreerSignalementPayload {
  targetType: CibleSignalement;
  targetId: number;
  targetLabel?: string | null;
  reportType: MotifSignalement;
  reason: string;
  details?: string | null;
}

export interface DecisionRequest {
  decision: string;
  note: string;
}
