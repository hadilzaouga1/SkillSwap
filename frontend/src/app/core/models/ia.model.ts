export interface IaCompetence {
  id: number;
  titre: string;
  niveau: string | null;
  categorie: string | null;
  etudiantId: number | null;
}

export interface IaPartenaire {
  userId: number;
  nom: string;
  competenceId: number | null;
  competenceTitre: string;
  niveau: string | null;
  categorie: string | null;
  noteMoyenne: number | null;
  score: number;
  raison: string;
}

export interface IaChatReponse {
  reply: string;
  suggestions: string[];
  skills: IaCompetence[];
  partners?: IaPartenaire[];
  provider: string;
}

export interface IaMessage {
  role: 'user' | 'assistant';
  content: string;
  skills?: IaCompetence[];
  partners?: IaPartenaire[];
}

export interface IaBrouillonSeance {
  title: string;
  summary?: string | null;
  description: string;
  objectives: string[];
  outline: { title: string; minutes: number }[];
  prerequisites?: string | null;
  audience?: string | null;
  level?: 'DEBUTANT' | 'INTERMEDIAIRE' | 'AVANCE' | null;
  format?: string | null;
  mode?: string | null;
  deliveryNotes?: string | null;
  materials?: string | null;
  language?: string | null;
}

export interface IaAnalyseModeration {
  summary: string;
  severity: 'FAIBLE' | 'MOYENNE' | 'ELEVEE';
  proposedDecision: 'DEMANDER_PRECISIONS' | 'AVERTIR_OU_AJUSTER' | 'ESCALADER_OU_SANCTIONNER';
  confidence: number;
  keyPoints: string[];
  suggestedActions: string[];
  humanValidationRequired: boolean;
  disclaimer: string;
}

export interface IaModerationReponse {
  analysis: IaAnalyseModeration;
  provider: string;
}