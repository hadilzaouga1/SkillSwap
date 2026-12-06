import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { API_URLS } from '../config/api.config';
import {
  IaBrouillonSeance,
  IaChatReponse,
  IaMessage,
  IaModerationReponse,
} from '../models/ia.model';

export interface PreAnalyseSignalementPayload {
  reportType?: string;
  targetType?: 'SKILL' | 'EXCHANGE' | 'SESSION' | 'REVIEW' | 'USER';
  targetId?: number | string | null;
  reason: string;
  details?: string;
  historyCount?: number;
}

@Injectable({ providedIn: 'root' })
export class IaService {
  private readonly baseUrl = `${API_URLS.gateway}/ai`;

  constructor(private http: HttpClient) {}

  chat(
    message: string,
    history: IaMessage[] = [],
    context: { page?: string } = {}
  ): Observable<IaChatReponse> {
    return this.http.post<IaChatReponse>(`${this.baseUrl}/chat`, {
      message,
      history,
      context,
    });
  }

  brouillonCompetence(
    titre: string,
    niveau?: 'DEBUTANT' | 'INTERMEDIAIRE' | 'AVANCE' | null
  ): Observable<{ description: string; disponibilites?: string | null; provider: string }> {
    return this.http.post<{ description: string; disponibilites?: string | null; provider: string }>(
      `${this.baseUrl}/skill-draft`,
      { titre, niveau: niveau ?? null }
    );
  }

  brouillonSeance(payload: {
    skillTitle: string;
    level?: 'DEBUTANT' | 'INTERMEDIAIRE' | 'AVANCE' | null;
    durationHours?: number | null;
    mode?: 'ONLINE' | 'IN_PERSON' | 'HYBRID' | null;
    extra?: string | null;
  }): Observable<{ draft: IaBrouillonSeance; provider: string }> {
    return this.http.post<{ draft: IaBrouillonSeance; provider: string }>(
      `${this.baseUrl}/session-draft`,
      payload
    );
  }

  ameliorer(
    text: string,
    kind: 'description' | 'skill' | 'request' | 'review' = 'description'
  ): Observable<{ text: string; tips: string[]; provider: string }> {
    return this.http.post<{ text: string; tips: string[]; provider: string }>(
      `${this.baseUrl}/improve-text`,
      { text, kind }
    );
  }

  preAnalyserSignalement(payload: PreAnalyseSignalementPayload): Observable<IaModerationReponse> {
    return this.http.post<IaModerationReponse>(`${this.baseUrl}/moderation-assist`, payload);
  }
}