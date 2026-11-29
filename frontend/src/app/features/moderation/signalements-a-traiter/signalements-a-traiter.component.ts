import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { SignalementService } from '../../../core/services/signalement.service';
import { Signalement, DecisionRequest } from '../../../core/models/signalement.model';
import { messageErreur } from '../../../core/utils/erreur.util';

@Component({
  selector: 'app-signalements-a-traiter',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './signalements-a-traiter.component.html',
  styleUrl: './signalements-a-traiter.component.scss'
})
export class SignalementsATraiterComponent implements OnInit {
  signalements: Signalement[] = [];
  loading = true;
  erreur = '';
  
  selectedSignalement: Signalement | null = null;
  decision = 'ACCEPTE';
  note = '';

  constructor(private signalementService: SignalementService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.loading = true;
    this.erreur = '';
    this.signalementService.getSignalements('OPEN').subscribe({
      next: (data) => { this.signalements = data; this.loading = false; },
      error: (err) => { this.erreur = messageErreur(err); this.loading = false; }
    });
  }

  ouvrirDecision(s: Signalement): void {
    this.selectedSignalement = s;
    this.decision = 'ACCEPTE';
    this.note = '';
  }

  annulerDecision(): void {
    this.selectedSignalement = null;
  }

  validerDecision(): void {
    if (!this.selectedSignalement) return;
    
    const request: DecisionRequest = { decision: this.decision, note: this.note };
    
    this.signalementService.resoudreSignalement(this.selectedSignalement.id, request).subscribe({
      next: () => {
        this.selectedSignalement = null;
        this.charger();
      },
      error: (err) => { this.erreur = messageErreur(err); }
    });
  }
}