import {randomUUID} from 'node:crypto';
import {quotaUpdate,VocabularyIssue} from './lexicon.mjs';

// The legacy variable may be present on an older revision. An explicitly configured zero
// pauses paid AI. Reject malformed settings rather than accidentally raising a spending cap.
export function paidLimits(env) {
  function limit(value, fallback) {
    if (value === undefined) return fallback;
    if (!/^\d+$/.test(value) || !Number.isSafeInteger(Number(value)) || Number(value) > 600) {
      throw new VocabularyIssue(503, 'quota_config', 'The vocabulary service has an invalid paid AI limit.');
    }
    return Number(value);
  }
  return {
    account: limit(env.ANCHOR_LEXICON_DAILY_LIMIT ?? env.ANCHOR_DAILY_LIMIT, 10),
    service: limit(env.ANCHOR_LEXICON_GLOBAL_DAILY_LIMIT, 600)
  };
}

// All instances share a daily budget in the existing database. The per-attempt document
// contains only its UTC day; its opaque key prevents replay after an app restart or day change.
export class VocabularyBudget {
  constructor(db) { this.db = db; }

  async reserve(owner, requestId, limits) {
    const account = this.db.collection('anchorAccounts').doc(owner);
    const id = requestId || randomUUID(); // Compatibility with earlier clients
    const receipt = account.collection('vocabularyAttempts').doc(id);
    return this.db.runTransaction(async tx => {
      const now = Date.now();
      const day = new Date(now).toISOString().slice(0, 10);
      const shared = this.db.collection('anchorVocabularyBudget').doc(day);
      const [userState, prior, serviceState] = await tx.getAll(account, receipt, shared);
      const old = userState.data() || {};
      if (old.deleted) throw new VocabularyIssue(403, 'account_unavailable', 'Vocabulary account unavailable.');
      if (prior.exists) throw new VocabularyIssue(409, 'already_submitted', 'This AI lookup was already submitted.');
      const counters = quotaUpdate(old, id, now, limits.account);
      const count = serviceState.data()?.count ?? 0;
      if (count >= limits.service) throw new VocabularyIssue(429, 'global_daily_limit',
        'The shared daily AI budget is used. Saving entries and free dictionary lookups remain available.',
        Math.ceil((86400000 - now % 86400000) / 1000));
      tx.set(account, userState.exists ? counters : {...counters, createdAt:new Date(now), deleted:false}, {merge:true});
      tx.set(shared, {count:count + 1});
      tx.create(receipt, {day});
      return {account, shared, receipt, id, day, accountUsed:counters.lexiconCount, serviceUsed:count+1};
    });
  }

  // Refund only a definitive rejection before generation. Network timeouts and interrupted
  // replies may have incurred a charge. Reserving before calling keeps their exposure bounded.
  async refund({account, shared, receipt, id, day}) {
    await this.db.runTransaction(async tx => {
      const [userState, prior, serviceState] = await tx.getAll(account, receipt, shared);
      if (!prior.exists || prior.data().refunded) return;
      const old = userState.data();
      if (old?.lexiconDay === day && old.lexiconRequestIds?.includes(id)) {
        tx.update(account, {lexiconCount:Math.max(0, old.lexiconCount - 1),
          lexiconRequestIds:old.lexiconRequestIds.filter(value => value !== id)});
      }
      if (serviceState.exists) tx.update(shared, {count:Math.max(0, serviceState.data().count - 1)});
      tx.update(receipt, {refunded:true});
    });
  }
}

export const rejectedBeforeGeneration = code =>
  ['provider_credentials','provider_not_configured','provider_access','provider_quota','provider_busy'].includes(code);

// Each instance admits at most four provider requests at a time. During an authentication,
// access or quota outage, avoid reserving and refunding repeatedly for the same failure.
export class ProviderSlots {
  active = 0;
  blockedUntil = 0;
  error = null;

  async run(work) {
    if (Date.now() < this.blockedUntil) throw this.error;
    if (this.active >= 4) throw new VocabularyIssue(429, 'service_busy', 'All AI lookup slots are busy.', 3);
    this.active++;
    try {
      return await work();
    } catch (error) {
      if (rejectedBeforeGeneration(error.code)) {
        this.blockedUntil = Date.now() + 60000;
        this.error = error;
      }
      throw error;
    } finally {
      this.active--;
    }
  }
}
