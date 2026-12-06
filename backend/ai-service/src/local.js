import { FAQ, SUGGESTIONS_PAR_PAGE, MOTS_VIDES } from './knowledge.js';

export const sansAccents = (s) => s.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();

export function motsCles(message) {
  return sansAccents(message)
    .replace(/[^a-z0-9+#.\s]/g, ' ')
    .split(/\s+/)
    .filter((m) => m.length >= 2 && !MOTS_VIDES.has(m))
    .slice(0, 4);
}

const INTENTION_RECHERCHE =
  /(apprendre|cherche|trouver|veux|voudrais|besoin|cours de|aide en|reviser|progresser|competence|partenaire|binome|recommande)/;

export function suggestionsPour(page) {
  const cle = Object.keys(SUGGESTIONS_PAR_PAGE).find((k) => k !== 'defaut' && String(page || '').includes(k));
  return SUGGESTIONS_PAR_PAGE[cle] || SUGGESTIONS_PAR_PAGE.defaut;
}

export function recommanderPartenaires({ competences = [], profilEtudiant = null, besoinTexte = '' }) {
  const niveauSouhaite = profilEtudiant?.niveau || profilEtudiant?.level || null;
  const besoinNormalise = sansAccents(besoinTexte);

  const candidats = competences
    .filter((c) => c.etudiantId && Number(c.etudiantId) !== Number(profilEtudiant?.id))
    .map((c) => {
      let score = 50;
      const raisons = [`Propose « ${c.titre} »`];

      if (c.categorie) {
        score += 10;
        raisons.push(`catégorie ${c.categorie}`);
      }
      if (c.niveau) {
        raisons.push(`niveau ${c.niveau.toLowerCase()}`);
        if (niveauSouhaite && String(c.niveau).toUpperCase() === String(niveauSouhaite).toUpperCase()) {
          score += 15;
        }
      }
      if (typeof c.noteMoyenne === 'number' && c.noteMoyenne > 0) {
        score += Math.min(20, Math.round(c.noteMoyenne * 4));
        raisons.push(`note ${c.noteMoyenne.toFixed(1)}/5`);
      }
      if (besoinNormalise && c.titre && besoinNormalise.includes(sansAccents(c.titre))) {
        score += 10;
      }

      return {
        userId: Number(c.etudiantId),
        nom: c.prestataireNom || `Étudiant #${c.etudiantId}`,
        competenceId: c.id ?? null,
        competenceTitre: c.titre,
        niveau: c.niveau || null,
        categorie: c.categorie || null,
        noteMoyenne: typeof c.noteMoyenne === 'number' ? c.noteMoyenne : null,
        score: Math.min(99, score),
        raison: raisons.join(' · '),
      };
    });

  const parUtilisateur = new Map();
  for (const item of candidats.sort((a, b) => b.score - a.score)) {
    if (!parUtilisateur.has(item.userId)) parUtilisateur.set(item.userId, item);
  }
  return Array.from(parUtilisateur.values()).slice(0, 4);
}

export function repondreLocal(message, context = {}, competences = [], partenaires = []) {
  const m = sansAccents(message);

  if (competences.length || partenaires.length) {
    const lignesComp = competences
      .slice(0, 5)
      .map((c) => `• ${c.titre}${c.niveau ? ` (${c.niveau.toLowerCase()})` : ''}${c.prestataireNom ? ` — par ${c.prestataireNom}` : ''}`);
    const lignesPart = partenaires
      .slice(0, 3)
      .map((p) => `• ${p.nom} (${p.raison})`);

    const parties = [];
    if (lignesComp.length) parties.push(`Compétences trouvées :\n${lignesComp.join('\n')}`);
    if (lignesPart.length) parties.push(`Partenaires suggérés :\n${lignesPart.join('\n')}`);
    parties.push("Ouvre la fiche qui t'intéresse pour consulter les détails ou envoyer une demande d'échange.");

    return {
      reply: parties.join('\n\n'),
      suggestions: ['Comment demander un échange ?', 'Comment fonctionnent les crédits ?'],
      skills: competences.slice(0, 5),
      partners: partenaires.slice(0, 4),
    };
  }

  if (INTENTION_RECHERCHE.test(m) && motsCles(message).length) {
    return {
      reply:
        "Je n'ai trouvé aucune compétence ni partenaire correspondant pour le moment. Essaie un mot plus général, ou propose toi-même une compétence : d'autres étudiants chercheront peut-être la même chose.",
      suggestions: ['Comment proposer une compétence ?'],
      skills: [],
      partners: [],
    };
  }

  let meilleur = null;
  let score = 0;
  for (const f of FAQ) {
    const s = f.mots.filter((mot) => m.includes(mot)).length;
    if (s > score) {
      meilleur = f;
      score = s;
    }
  }
  if (meilleur) return { reply: meilleur.reponse, suggestions: meilleur.suggestions, skills: [], partners: [] };

  return {
    reply:
      "Je ne suis pas sûr de bien comprendre. Je peux t'expliquer les crédits, les échanges, les fiches de séance ou les avis, ou te recommander des compétences et partenaires (dis par exemple « je veux apprendre Java »).",
    suggestions: suggestionsPour(context.page),
    skills: [],
    partners: [],
  };
}

export function analyserSignalementLocal({
  reportType = 'OTHER',
  targetType = 'EXCHANGE',
  targetId = null,
  reason = '',
  details = '',
  historyCount = 0,
}) {
  const texte = sansAccents(`${reason} ${details}`);
  const signauxCritiques = /(arnaque|fraude|harcelement|menace|insulte|spam|abus|faux|plagiat|illicite|vol)/;
  const signauxModeres = /(retard|absent|annulation|incomplet|hors sujet|mauvaise qualite|inadapte)/;

  let gravite = 'FAIBLE';
  let decisionProposee = 'DEMANDER_PRECISIONS';
  let confiance = 0.65;

  if (signauxCritiques.test(texte) || historyCount >= 3) {
    gravite = 'ELEVEE';
    decisionProposee = 'ESCALADER_OU_SANCTIONNER';
    confiance = 0.85;
  } else if (signauxModeres.test(texte) || historyCount >= 1) {
    gravite = 'MOYENNE';
    decisionProposee = 'AVERTIR_OU_AJUSTER';
    confiance = 0.74;
  }

  const resume =
    `Signalement (${reportType}) sur ${targetType}${targetId ? ` #${targetId}` : ''} : ` +
    `${reason.trim()}${details ? ` — ${details.trim()}` : ''}`.slice(0, 450);

  const pointsAttention = [
    'Vérifier les preuves factuelles (messages, fiche de séance, historique des échanges) avant toute action.',
    historyCount > 0
      ? `Historique signalé : ${historyCount} antécédent(s) recensé(s) sur ce compte/contenu.`
      : 'Aucun antécédent signalé dans les données fournies.',
    'Ne pas effectuer de transfert de crédits ni de sanction définitive sans validation humaine.',
  ];

  const actionsSuggerees =
    decisionProposee === 'ESCALADER_OU_SANCTIONNER'
      ? [
          'Examiner les pièces jointes et l’historique complet des échanges.',
          'Proposer une mesure proportionnée (suspension temporaire ou rejet du contenu) à valider par un administrateur/modérateur.',
        ]
      : decisionProposee === 'AVERTIR_OU_AJUSTER'
        ? [
            'Envoyer un rappel des règles de la communauté ou demander une mise à jour de la compétence/séance.',
            'Clore le signalement une fois la correction vérifiée.',
          ]
        : [
            'Demander des précisions complémentaires au signaleur ou à la partie concernée.',
            'Classer sans suite si le motif ne relève pas d’une infraction aux règles SkillSwap.',
          ];

  return {
    summary: resume,
    severity: gravite,
    proposedDecision: decisionProposee,
    confidence: confiance,
    keyPoints: pointsAttention,
    suggestedActions: actionsSuggerees,
    humanValidationRequired: true,
    disclaimer:
      'Aide à la décision uniquement : l’agent IA ne prend aucune décision finale ni sanction ; la validation revient au modérateur.',
  };
}

const arrondi5 = (n) => Math.max(5, Math.round(n / 5) * 5);

export function brouillonSeance({ skillTitle, level, durationHours, mode, extra }) {
  const titre = skillTitle.trim();
  const total = Math.max(30, Math.round((durationHours || 1) * 60));
  const parts = [
    ['Accueil et objectifs', 0.1],
    ['Notions essentielles', 0.3],
    ['Pratique guidée', 0.35],
    ['Mise en situation', 0.15],
    ['Bilan et questions', 0.1],
  ];
  const outline = parts.map(([t, p]) => ({ title: t, minutes: arrondi5(total * p) }));
  const complement = extra ? ` ${extra.trim().replace(/[.!?]*$/, '.')}` : '';
  return {
    title: `${titre} : séance d'initiation`.slice(0, 160),
    summary: `Une séance pratique pour découvrir ${titre} pas à pas.`,
    description: `Cette séance de ${durationHours || 1} h t'aide à comprendre et à pratiquer ${titre}. Nous commencerons par les notions essentielles, puis nous mettrons en pratique avec des exercices guidés et une courte mise en situation.${complement} À la fin, tu sauras quoi faire pour continuer à progresser seul.`,
    objectives: [
      `Comprendre les bases de ${titre}`,
      `Réaliser un premier exercice concret en autonomie`,
      `Savoir où continuer à apprendre`,
    ],
    outline,
    prerequisites: level === 'AVANCE' ? 'Bonne maîtrise des bases' : 'Aucun prérequis, juste de la curiosité',
    audience: 'Étudiants débutants ou curieux',
    level: level || 'DEBUTANT',
    format: (durationHours || 1) <= 2 ? 'ATELIER' : 'COURS',
    mode: mode || 'ONLINE',
    deliveryNotes: "Explications courtes suivies d'exercices en direct ; partage d'écran ; temps de questions à la fin.",
    materials: 'Un ordinateur et de quoi prendre des notes',
  };
}

export function ameliorerLocal(texte, kind) {
  let t = texte
    .replace(/\s+/g, ' ')
    .replace(/\s+([,.;:!?])/g, '$1')
    .replace(/([,.;:!?])(?=\p{L})/gu, '$1 ')
    .trim();
  t = t.charAt(0).toUpperCase() + t.slice(1);
  if (!/[.!?…]$/.test(t)) t += '.';
  const tips = [];
  const min = { description: 80, skill: 60, request: 30, review: 20 }[kind] ?? 30;
  if (t.length < min) tips.push(`Ajoute des détails : ce texte est un peu court (vise au moins ${min} caractères).`);
  if (kind === 'description') tips.push("Précise ce que l'étudiant saura faire à la fin de la séance.");
  if (kind === 'skill') tips.push('Indique ton niveau et un exemple concret de ce que tu peux enseigner.');
  if (kind === 'request') tips.push('Dis ce que tu sais déjà et ce que tu voudrais obtenir de la séance.');
  if (kind === 'review') tips.push("Reste factuel et bienveillant : mentionne ce qui t'a aidé.");
  return { text: t, tips };
}

export function brouillonCompetence({ titre, niveau }) {
  const t = titre.trim();
  const n =
    { DEBUTANT: 'les bases', INTERMEDIAIRE: 'un niveau intermédiaire', AVANCE: 'un niveau avancé' }[niveau] || 'les bases';
  return {
    description: `Je propose de t'aider à progresser en ${t} (${n}). Nous partirons de tes objectifs, avec des explications simples et des exercices pratiques pour que tu puisses avancer seul ensuite.`,
    disponibilites: 'En soirée en semaine et le week-end (à adapter)',
  };
}