
import express from 'express';
import morgan from 'morgan';
import { z } from 'zod';

import {
  ApiError,
  authentifier,
  exigerModerateur,
  lireId,
  valider,
  creerClientEchanges,
  echangeDuParticipant,
  gestionErreurs
} from './core.js';

const avisSchema = z.object({
  rating: z.number()
      .int('La note doit être un entier')
      .min(1, 'Note minimale : 1')
      .max(5, 'Note maximale : 5'),

  comment: z.string()
      .trim()
      .max(500, '500 caractères maximum')
      .nullish()
      .transform((v) => v || null),
});

// Compatibilité avec Android et Angular
const signalementSchema = z.object({
  targetType: z.enum([
    'COMPETENCE',
    'ECHANGE',
    'SKILL',
    'USER',
    'EXCHANGE',
    'REVIEW'
  ]).default('SKILL'),

  targetId: z.coerce.number()
      .int()
      .positive('Identifiant cible requis'),

  targetLabel: z.string()
      .trim()
      .max(200)
      .nullish()
      .transform((v) => v || null),

  reportType: z.enum([
    'SPAM',
    'INAPPROPRIATE',
    'NO_SHOW',
    'MISLEADING',
    'OTHER'
  ]).default('INAPPROPRIATE'),

  reason: z.string()
      .trim()
      .min(1, 'Le motif est obligatoire')
      .max(300, '300 caractères maximum'),

  details: z.string()
      .trim()
      .max(1500, '1500 caractères maximum')
      .nullish()
      .transform((v) => v || null),
});

const traiterSignalementSchema = z.object({
  status: z.enum([
    'RESOLVED_WARNED',
    'RESOLVED_ACTION',
    'DISMISSED'
  ]),

  moderatorNote: z.string()
      .trim()
      .max(600, '600 caractères maximum')
      .nullish()
      .transform((v) => v || null),
});

// Ancien format de traitement conservé pour compatibilité
const decisionSchema = z.object({
  decision: z.string()
      .trim()
      .min(1, 'La décision est obligatoire')
      .max(50),

  note: z.string()
      .trim()
      .max(600, '600 caractères maximum')
      .nullish()
      .transform((v) => v || null),
});

export async function migrer(db) {

  // Table Reviews
  if (!(await db.schema.hasTable('reviews'))) {
    await db.schema.createTable('reviews', (t) => {
      t.increments('id');
      t.integer('exchange_id').notNullable();
      t.integer('reviewer_id').notNullable();
      t.integer('reviewee_id').notNullable().index();
      t.integer('rating').notNullable();
      t.string('comment', 500).nullable();
      t.string('skill_title', 160).nullable();
      t.timestamp('created_at').defaultTo(db.fn.now());

      t.unique(['exchange_id', 'reviewer_id']);
    });
  }

  // Table Reports
  if (!(await db.schema.hasTable('reports'))) {
    await db.schema.createTable('reports', (t) => {
      t.increments('id');
      t.integer('reporter_id').notNullable().index();

      t.string('target_type', 24).notNullable();
      t.integer('target_id').notNullable().index();
      t.string('target_label', 200).nullable();

      t.string('report_type', 32).notNullable();
      t.string('reason', 300).notNullable();
      t.string('details', 1500).nullable();

      t.string('status', 24).notNullable().defaultTo('PENDING').index();

      t.integer('handled_by').nullable();
      t.string('moderator_note', 600).nullable();

      t.timestamp('created_at').defaultTo(db.fn.now());
      t.timestamp('handled_at').nullable();
    });
  }
}

// ============================================================
// BADGE DE REPUTATION
// ============================================================

export function badge(moyenne, nb) {

  if (nb >= 3 && moyenne >= 4.5) {
    return {
      code: 'EXPERT',
      label: 'Expert fiable'
    };
  }

  if (nb >= 1 && moyenne >= 4) {
    return {
      code: 'WELL_RATED',
      label: 'Bien noté'
    };
  }

  return null;
}

export function creerApp({
                           db,
                           fetchExchange = creerClientEchanges(),
                           journal = true
                         } = {}) {

  const app = express();

  app.disable('x-powered-by');

  if (journal) {
    app.use(morgan('tiny'));
  }

  app.use(express.json({ limit: '50kb' }));

  // Health check
  app.get('/health', (_q, res) => {
    res.json({
      status: 'UP',
      service: 'trust-service'
    });
  });

  // Authentification des routes
  app.use('/api/reviews', authentifier);
  app.use('/api/reports', authentifier);

  const vue = (r) => ({
    id: r.id,
    exchangeId: r.exchange_id,
    reviewerId: r.reviewer_id,
    revieweeId: r.reviewee_id,
    rating: r.rating,
    comment: r.comment,
    skillTitle: r.skill_title,
    createdAt: r.created_at
  });

  const vueSignalement = (r) => ({
    id: r.id,
    reporterId: r.reporter_id,
    targetType: r.target_type,
    targetId: r.target_id,
    targetLabel: r.target_label,
    reportType: r.report_type,
    reason: r.reason,
    details: r.details,
    status: r.status,
    handledBy: r.handled_by,
    moderatorNote: r.moderator_note,
    decisionNote: r.moderator_note,
    createdAt: r.created_at,
    handledAt: r.handled_at
  });

  async function reputation(userId) {

    const l = await db('reviews')
        .where({ reviewee_id: userId });

    const nb = l.length;

    const moyenne = nb
        ? Math.round(
        (l.reduce((s, r) => s + r.rating, 0) / nb) * 10
    ) / 10
        : 0;

    const repartition = {
      1: 0,
      2: 0,
      3: 0,
      4: 0,
      5: 0
    };

    l.forEach((r) => {
      repartition[r.rating] += 1;
    });

    return {
      userId,
      average: moyenne,
      count: nb,
      distribution: repartition,
      badge: badge(moyenne, nb),
      rows: l
    };
  }

  // Ajouter un avis après un échange terminé
  app.post('/api/reviews/exchange/:exchangeId', async (req, res) => {

    const id = lireId(
        req.params.exchangeId,
        "Identifiant d'échange"
    );

    const d = valider(avisSchema, req.body);

    const e = await echangeDuParticipant(
        fetchExchange,
        id,
        req.user
    );

    if (e.status !== 'COMPLETED') {
      throw new ApiError(
          409,
          "Vous pourrez donner votre avis une fois l'échange terminé"
      );
    }

    const cible = e.providerId === req.user.id
        ? e.requesterId
        : e.providerId;

    try {

      await db('reviews').insert({
        exchange_id: id,
        reviewer_id: req.user.id,
        reviewee_id: cible,
        rating: d.rating,
        comment: d.comment,
        skill_title: e.skillTitle ?? null
      });

    } catch (err) {

      if (/unique/i.test(String(err.message))) {
        throw new ApiError(
            409,
            "Vous avez déjà donné votre avis sur cet échange"
        );
      }

      throw err;
    }

    const r = await db('reviews')
        .where({
          exchange_id: id,
          reviewer_id: req.user.id
        })
        .first();

    res.status(201).json(vue(r));
  });

  // Consulter les avis d'un échange
  app.get('/api/reviews/exchange/:exchangeId', async (req, res) => {

    const id = lireId(
        req.params.exchangeId,
        "Identifiant d'échange"
    );

    const e = await echangeDuParticipant(
        fetchExchange,
        id,
        req.user
    );

    const mine = await db('reviews')
        .where({
          exchange_id: id,
          reviewer_id: req.user.id
        })
        .first();

    const theirs = mine
        ? await db('reviews')
            .where({
              exchange_id: id,
              reviewee_id: req.user.id
            })
            .first()
        : null;

    res.json({
      canReview: e.status === 'COMPLETED' && !mine,
      status: e.status,
      mine: mine ? vue(mine) : null,
      theirs: theirs ? vue(theirs) : null
    });
  });

  // Consulter la réputation d'un utilisateur
  app.get('/api/reviews/user/:userId', async (req, res) => {

    const uid = lireId(
        req.params.userId,
        "Identifiant d'étudiant"
    );

    const rep = await reputation(uid);

    const { rows, ...resume } = rep;

    res.json({
      ...resume,

      reviews: rows
          .sort((a, b) => b.id - a.id)
          .slice(0, 20)
          .map((r) => ({
            ...vue(r),
            reviewerId: undefined
          }))
    });
  });

  // Résumé des réputations de plusieurs utilisateurs
  app.get('/api/reviews/summary', async (req, res) => {

    const ids = String(req.query.userIds ?? '')
        .split(',')
        .map(Number)
        .filter((n) => Number.isInteger(n) && n > 0)
        .slice(0, 100);

    const out = {};

    for (const uid of ids) {

      const {
        rows,
        distribution,
        ...resume
      } = await reputation(uid);

      out[uid] = {
        average: resume.average,
        count: resume.count,
        badge: resume.badge
      };
    }

    res.json(out);
  });

  // Créer un signalement
  app.post('/api/reports', async (req, res) => {

    const d = valider(signalementSchema, req.body);

    const [insertedId] = await db('reports').insert({

      reporter_id: req.user.id,

      target_type: d.targetType,
      target_id: d.targetId,
      target_label: d.targetLabel,

      report_type: d.reportType,
      reason: d.reason,
      details: d.details,

      status: 'PENDING'
    });

    const id = typeof insertedId === 'object'
        ? insertedId.id
        : insertedId;

    const row = await db('reports')
        .where({ id })
        .first();

    res.status(201).json(vueSignalement(row));
  });

  // Consulter les signalements : modérateur uniquement
  app.get('/api/reports', exigerModerateur, async (req, res) => {

    const status = String(req.query.status || '')
        .trim()
        .toUpperCase();

    const query = db('reports')
        .orderBy('id', 'desc')
        .limit(100);

    if (status && status !== 'ALL') {
      query.where({ status });
    }

    const rows = await query;

    res.json(rows.map(vueSignalement));
  });

  // Traiter un signalement : nouvelle route
  app.patch('/api/reports/:id/handle', exigerModerateur, async (req, res) => {

    const id = lireId(
        req.params.id,
        'Identifiant du signalement'
    );

    const d = valider(
        traiterSignalementSchema,
        req.body
    );

    const existing = await db('reports')
        .where({ id })
        .first();

    if (!existing) {
      throw new ApiError(
          404,
          'Signalement introuvable'
      );
    }

    if (
        existing.status !== 'PENDING' &&
        existing.status !== 'OPEN'
    ) {
      throw new ApiError(
          409,
          'Ce signalement a déjà été traité'
      );
    }

    await db('reports')
        .where({ id })
        .update({
          status: d.status,
          handled_by: req.user.id,
          moderator_note: d.moderatorNote,
          handled_at: db.fn.now()
        });

    const updated = await db('reports')
        .where({ id })
        .first();

    res.json(vueSignalement(updated));
  });

  // Ancienne route conservée pour compatibilité
  app.patch('/api/reports/:id/resolve', exigerModerateur, async (req, res) => {

    const id = lireId(
        req.params.id,
        'Identifiant du signalement'
    );

    const d = valider(decisionSchema, req.body);

    const existing = await db('reports')
        .where({ id })
        .first();

    if (!existing) {
      throw new ApiError(
          404,
          'Signalement introuvable'
      );
    }

    if (
        existing.status !== 'PENDING' &&
        existing.status !== 'OPEN'
    ) {
      throw new ApiError(
          409,
          'Ce signalement a déjà été traité'
      );
    }

    const decision = d.decision.trim().toUpperCase();

    const status = [
      'RESOLVED_WARNED',
      'RESOLVED_ACTION',
      'DISMISSED'
    ].includes(decision)
        ? decision
        : decision.slice(0, 24);

    await db('reports')
        .where({ id })
        .update({
          status,
          handled_by: req.user.id,
          moderator_note: d.note,
          handled_at: db.fn.now()
        });

    const updated = await db('reports')
        .where({ id })
        .first();

    res.json(vueSignalement(updated));
  });
  
  app.use((_req, _res, next) => {
    next(new ApiError(404, 'Route introuvable'));
  });

  app.use(gestionErreurs);

  return app;
}
