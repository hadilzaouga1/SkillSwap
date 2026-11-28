import { Component, EventEmitter, Input, Output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { SignalementService } from '../../core/services/signalement.service';
import { CibleSignalement, MotifSignalement } from '../../core/models/signalement.model';
import { messageErreur } from '../../core/utils/erreur.util';

@Component({
  selector: 'app-signaler-modal',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div *ngIf="ouvert" class="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div class="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl border border-gray-100 space-y-4">
        <div class="flex items-center justify-between">
          <h3 class="text-lg font-bold text-gray-900">Signaler un contenu ou comportement</h3>
          <button type="button" (click)="fermer()" class="text-gray-400 hover:text-gray-700 text-xl leading-none">&times;</button>
        </div>

        <p *ngIf="targetLabel" class="text-xs font-medium text-gray-500 bg-gray-50 rounded-xl px-3 py-2">
          Élément concerné : <span class="font-bold text-gray-800">{{ targetLabel }}</span>
        </p>

        <div class="space-y-1">
          <label class="block text-xs font-bold text-gray-600 uppercase">Catégorie du motif</label>
          <select [(ngModel)]="reportType" name="reportType"
                  class="w-full rounded-xl border border-gray-200 px-3 py-2 text-sm text-gray-800 outline-none focus:ring-2 focus:ring-primary/40">
            <option value="INAPPROPRIATE">Contenu inapproprié</option>
            <option value="SPAM">Spam / publicité</option>
            <option value="MISLEADING">Informations trompeuses</option>
            <option value="NO_SHOW">Absence / manquement à une séance</option>
            <option value="OTHER">Autre motif</option>
          </select>
        </div>

        <div class="space-y-1">
          <label class="block text-xs font-bold text-gray-600 uppercase">Résumé du motif *</label>
          <input type="text" [(ngModel)]="reason" name="reason" maxlength="300"
                 placeholder="Ex. : Description non conforme ou comportement inapproprié"
                 class="w-full rounded-xl border border-gray-200 px-3 py-2 text-sm text-gray-800 outline-none focus:ring-2 focus:ring-primary/40" />
        </div>

        <div class="space-y-1">
          <label class="block text-xs font-bold text-gray-600 uppercase">Détails complémentaires (facultatif)</label>
          <textarea [(ngModel)]="details" name="details" rows="3" maxlength="1500"
                    placeholder="Précisez les faits observés pour aider le modérateur..."
                    class="w-full rounded-xl border border-gray-200 px-3 py-2 text-sm text-gray-800 outline-none focus:ring-2 focus:ring-primary/40"></textarea>
        </div>

        <p *ngIf="erreur" class="text-xs font-medium text-red-600">{{ erreur }}</p>
        <p *ngIf="succes" class="text-xs font-medium text-emerald-700">{{ succes }}</p>

        <div class="flex justify-end gap-2 pt-2">
          <button type="button" (click)="fermer()"
                  class="px-4 py-2 rounded-xl text-sm font-bold text-gray-600 hover:bg-gray-100">Annuler</button>
          <button type="button" (click)="envoyer()" [disabled]="enCours || reason.trim().length < 3"
                  class="px-4 py-2 rounded-xl text-sm font-bold bg-red-600 text-white hover:bg-red-700 disabled:opacity-50">
            {{ enCours ? 'Envoi...' : 'Envoyer le signalement' }}
          </button>
        </div>
      </div>
    </div>
  `,
})
export class SignalerModalComponent {
  @Input() ouvert = false;
  @Input({ required: true }) targetType!: CibleSignalement;
  @Input({ required: true }) targetId!: number;
  @Input() targetLabel: string | null = null;
  @Output() ferme = new EventEmitter<void>();
  @Output() signale = new EventEmitter<void>();

  reportType: MotifSignalement = 'INAPPROPRIATE';
  reason = '';
  details = '';
  enCours = false;
  erreur = '';
  succes = '';

  constructor(private signalementService: SignalementService) {}

  fermer(): void {
    this.erreur = '';
    this.succes = '';
    this.ferme.emit();
  }

  envoyer(): void {
    if (this.reason.trim().length < 3 || this.enCours) return;
    this.enCours = true;
    this.erreur = '';
    this.succes = '';

    this.signalementService
      .signaler({
        targetType: this.targetType,
        targetId: this.targetId,
        targetLabel: this.targetLabel,
        reportType: this.reportType,
        reason: this.reason.trim(),
        details: this.details.trim() || null,
      })
      .subscribe({
        next: () => {
          this.enCours = false;
          this.succes = 'Signalement transmis à la modération.';
          this.reason = '';
          this.details = '';
          this.signale.emit();
          setTimeout(() => this.fermer(), 700);
        },
        error: (err) => {
          this.enCours = false;
          this.erreur = messageErreur(err);
        },
      });
  }
}