
import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { API_URLS } from '../config/api.config';
import {
  CreerSignalementPayload,
  DecisionRequest,
  Signalement,
  StatutSignalement,
} from '../models/signalement.model';

@Injectable({ providedIn: 'root' })
export class SignalementService {
  private readonly baseUrl = API_URLS.reports;

  constructor(private http: HttpClient) {}

  // Créer un nouveau signalement
  signaler(payload: CreerSignalementPayload): Observable<Signalement> {
    return this.http.post<Signalement>(this.baseUrl, payload);
  }

  // Nouvelle méthode : lister les signalements
  lister(status?: StatutSignalement | 'ALL'): Observable<Signalement[]> {
    let params = new HttpParams();

    if (status && status !== 'ALL') {
      params = params.set('status', status);
    }

    return this.http.get<Signalement[]>(this.baseUrl, { params });
  }

  // Ancienne méthode conservée pour compatibilité
  getSignalements(statut: string = 'OPEN'): Observable<Signalement[]> {
    const params = new HttpParams().set('status', statut);

    return this.http.get<Signalement[]>(this.baseUrl, { params });
  }

  // Nouvelle méthode : traiter un signalement
  traiter(
    id: number,
    status: Exclude<StatutSignalement, 'PENDING'>,
    moderatorNote?: string | null
  ): Observable<Signalement> {
    return this.http.patch<Signalement>(`${this.baseUrl}/${id}/handle`, {
      status,
      moderatorNote: moderatorNote?.trim() || null,
    });
  }

  // Ancienne méthode conservée pour compatibilité
  resoudreSignalement(
    id: number,
    request: DecisionRequest
  ): Observable<Signalement> {
    return this.http.patch<Signalement>(
      `${this.baseUrl}/${id}/resolve`,
      request
    );
  }
}
