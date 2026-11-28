import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { API_URLS } from '../config/api.config';
import { CreerSignalementPayload, Signalement, StatutSignalement } from '../models/signalement.model';

@Injectable({ providedIn: 'root' })
export class SignalementService {
  private readonly baseUrl = API_URLS.reports;

  constructor(private http: HttpClient) {}

  signaler(payload: CreerSignalementPayload): Observable<Signalement> {
    return this.http.post<Signalement>(this.baseUrl, payload);
  }

  lister(status?: StatutSignalement | 'ALL'): Observable<Signalement[]> {
    let params = new HttpParams();
    if (status && status !== 'ALL') {
      params = params.set('status', status);
    }
    return this.http.get<Signalement[]>(this.baseUrl, { params });
  }

  traiter(id: number, status: Exclude<StatutSignalement, 'PENDING'>, moderatorNote?: string | null): Observable<Signalement> {
    return this.http.patch<Signalement>(`${this.baseUrl}/${id}/handle`, {
      status,
      moderatorNote: moderatorNote?.trim() || null,
    });
  }
}