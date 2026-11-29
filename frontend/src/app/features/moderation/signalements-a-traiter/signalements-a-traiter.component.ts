
import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';

import { SignalementService } from '../../../core/services/signalement.service';
import { IaService } from '../../../core/services/ia.service';

import {
  Signalement,
  StatutSignalement,
} from '../../../core/models/signalement.model';

import { IaAnalyseModeration } from '../../../core/models/ia.model';
import { messageErreur } from '../../../core/utils/erreur.util';

@Component({
  selector: 'app-signalements-a-traiter',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="space-y-6">
      <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 class="text-2xl font-extrabold text-gray-900">
            Signalements à traiter
          </h1>
          <p class="text-sm text-gray-500 mt-1">
            Pré-analyse assistée par IA (non contraignante) — la décision
            finale appartient au modérateur.
          </p>
        </div>

        <select
          [(ngModel)]="filtreStatut"
          (ngModelChange)="charger()"
          class="rounded-xl border border-gray-200 bg-white px-4 py-2 text-sm font-bold text-gray-700 outline-none"
        >
          <option value="ALL">Tous les signalements</option>
          <option value="PENDING">En attente</option>
          <option value="RESOLVED_WARNED">Avertissement envoyé</option>
          <option value="RESOLVED_ACTION">Traités</option>
          <option value="DISMISSED">Classés sans suite</option>
        </select>
      </div>

      <p
        *ngIf="erreur"
        class="rounded-2xl bg-red-50 border border-red-200 p-4 text-sm text-red-700"
      >
        {{ erreur }}
      </p>

      <p *ngIf="chargement" class="text-sm text-gray-500">
        Chargement des signalements...
      </p>

      <div
        *ngIf="!chargement && signalements.length === 0"
        class="rounded-2xl bg-white p-8 text-center text-sm text-gray-500 border border-gray-100"
      >
        Aucun signalement trouvé pour ce filtre.
      </div>

      <div class="space-y-4">
        <div
          *ngFor="let s of signalements"
          class="rounded-2xl bg-white p-6 border border-gray-100 shadow-sm space-y-4"
        >
          <div class="flex flex-wrap items-start justify-between gap-3">
            <div>
              <div class="flex flex-wrap items-center gap-2">
                <span
                  class="rounded-lg bg-amber-50 text-amber-800 px-2.5 py-1 text-xs font-bold"
                >
                  {{ s.reportType }}
                </span>

                <span
                  class="rounded-lg bg-gray-100 text-gray-700 px-2.5 py-1 text-xs font-bold"
                >
                  {{ s.targetType }} #{{ s.targetId }}
                </span>

                <span
                  class="rounded-lg px-2.5 py-1 text-xs font-bold"
                  [ngClass]="{
                    'bg-orange-100 text-orange-800': s.status === 'PENDING',
                    'bg-emerald-100 text-emerald-800':
                      s.status === 'RESOLVED_ACTION',
                    'bg-blue-100 text-blue-800':
                      s.status === 'RESOLVED_WARNED',
                    'bg-gray-200 text-gray-800': s.status === 'DISMISSED'
                  }"
                >
                  {{ s.status }}
                </span>
              </div>

              <h3 class="text-lg font-bold text-gray-900 mt-2">
                {{ s.reason }}
              </h3>

              <p *ngIf="s.targetLabel" class="text-xs text-gray-500">
                Cible : {{ s.targetLabel }}
              </p>

              <p *ngIf="s.details" class="text-sm text-gray-700 mt-2">
                {{ s.details }}
              </p>
            </div>

            <button
              type="button"
              (click)="preAnalyser(s)"
              [disabled]="analyseEnCoursId === s.id || s.status !== 'PENDING'"
              class="rounded-xl bg-indigo-50 text-indigo-700 hover:bg-indigo-100 px-4 py-2 text-sm font-bold disabled:opacity-50"
            >
              {{
                analyseEnCoursId === s.id
                  ? 'Analyse IA...'
                  : '✨ Pré-analyser avec l’IA'
              }}
            </button>
          </div>

          <div
            *ngIf="analyses[s.id]"
            class="rounded-2xl bg-indigo-50/60 border border-indigo-100 p-4 space-y-2 text-sm"
          >
            <div class="flex flex-wrap items-center justify-between gap-2">
              <span class="font-bold text-indigo-950">
                Pré-analyse IA (suggestion non contraignante)
              </span>

              <span
                class="text-xs font-bold px-2.5 py-0.5 rounded-full bg-white text-indigo-800 border border-indigo-200"
              >
                Gravité : {{ analyses[s.id].severity }} · Piste :
                {{ analyses[s.id].proposedDecision }}
              </span>
            </div>

            <p class="text-gray-800">
              {{ analyses[s.id].summary }}
            </p>

            <ul
              *ngIf="analyses[s.id].keyPoints?.length"
              class="list-disc pl-5 text-xs text-gray-700 space-y-1"
            >
              <li *ngFor="let pt of analyses[s.id].keyPoints">
                {{ pt }}
              </li>
            </ul>

            <p class="text-[11px] font-medium text-indigo-900/80 pt-1">
              {{ analyses[s.id].disclaimer }}
            </p>
          </div>

          <div
            *ngIf="s.status === 'PENDING'"
            class="pt-3 border-t border-gray-100 space-y-2"
          >
            <input
              type="text"
              [(ngModel)]="notes[s.id]"
              [name]="'note_' + s.id"
              maxlength="600"
              placeholder="Note de décision du modérateur..."
              class="w-full rounded-xl border border-gray-200 px-3 py-2 text-sm text-gray-800 outline-none focus:ring-2 focus:ring-primary/40"
            />

            <div class="flex flex-wrap gap-2">
              <button
                type="button"
                (click)="decider(s, 'RESOLVED_ACTION')"
                class="rounded-xl bg-[#5B8A72] hover:bg-[#49725d] text-white px-4 py-2 text-xs font-bold"
              >
                Marquer comme traité
              </button>

              <button
                type="button"
                (click)="decider(s, 'RESOLVED_WARNED')"
                class="rounded-xl bg-blue-600 hover:bg-blue-700 text-white px-4 py-2 text-xs font-bold"
              >
                Envoyer un avertissement
              </button>

              <button
                type="button"
                (click)="decider(s, 'DISMISSED')"
                class="rounded-xl bg-gray-200 hover:bg-gray-300 text-gray-800 px-4 py-2 text-xs font-bold"
              >
                Classer sans suite
              </button>
            </div>
          </div>

          <div
            *ngIf="s.status !== 'PENDING' && s.moderatorNote"
            class="pt-3 border-t border-gray-100"
          >
            <p class="text-xs text-gray-500 italic">
              Note du modérateur : "{{ s.moderatorNote }}"
            </p>
          </div>
        </div>
      </div>
    </div>
  `,
})
export class SignalementsATraiterComponent implements OnInit {
  signalements: Signalement[] = [];

  filtreStatut: StatutSignalement | 'ALL' = 'ALL';
  chargement = false;
  erreur = '';

  analyseEnCoursId: number | null = null;

  analyses: Record<number, IaAnalyseModeration> = {};
  notes: Record<number, string> = {};

  constructor(
    private signalementService: SignalementService,
    private iaService: IaService
  ) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.erreur = '';

    this.signalementService.lister(this.filtreStatut).subscribe({
      next: (rows) => {
        this.signalements = rows;
        this.chargement = false;
      },
      error: (err) => {
        this.erreur = messageErreur(err);
        this.chargement = false;
      },
    });
  }

  preAnalyser(s: Signalement): void {
    this.analyseEnCoursId = s.id;
    this.erreur = '';

    const targetType =
      s.targetType === 'COMPETENCE'
        ? 'SKILL'
        : s.targetType === 'ECHANGE'
          ? 'EXCHANGE'
          : s.targetType;

    this.iaService
      .preAnalyserSignalement({
        reportType: s.reportType,
        targetType,
        targetId: s.targetId,
        reason: s.reason,
        details: s.details || '',
      })
      .subscribe({
        next: (res) => {
          this.analyses[s.id] = res.analysis;
          this.analyseEnCoursId = null;
        },
        error: (err) => {
          this.erreur = messageErreur(err);
          this.analyseEnCoursId = null;
        },
      });
  }

  decider(
    s: Signalement,
    status: Exclude<StatutSignalement, 'PENDING'>
  ): void {
    this.erreur = '';

    this.signalementService
      .traiter(s.id, status, this.notes[s.id])
      .subscribe({
        next: () => this.charger(),
        error: (err) => {
          this.erreur = messageErreur(err);
        },
      });
  }
}
