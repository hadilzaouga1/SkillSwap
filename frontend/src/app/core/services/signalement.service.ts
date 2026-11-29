import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Signalement, DecisionRequest } from '../models/signalement.model';
import { API_URLS } from '../config/api.config';

@Injectable({ providedIn: 'root' })
export class SignalementService {
  private apiUrl = API_URLS.gateway + '/reports';

  constructor(private http: HttpClient) {}

  getSignalements(statut: string = 'OPEN'): Observable<Signalement[]> {
    return this.http.get<Signalement[]>(`${this.apiUrl}?status=${statut}`);
  }

  resoudreSignalement(id: number, request: DecisionRequest): Observable<Signalement> {
    return this.http.patch<Signalement>(`${this.apiUrl}/${id}/resolve`, request);
  }
}