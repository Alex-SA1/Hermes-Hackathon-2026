import { authState } from '../auth';
import { createReflection, reflectionStage } from '../reflection/queue';
import type { NudgePolicy } from '../settings/contract';
import type { BrowserPatternEvent } from '../tracking/rules';
import { eligibleNudge, type NudgeChoice, type NudgeTicket } from './contract';

export const NUDGE_KEY = 'clemNudgeState';
const PREFIX = 'clem-pause:';
type Saved = { accountId: string; tickets: NudgeTicket[] };
let work: Promise<unknown> = Promise.resolve();
function serialize<T>(task: () => Promise<T>): Promise<T> {
  const next = work.then(task, task);
  work = next.catch(() => undefined);
  return next;
}
function validTicket(value: unknown): value is NudgeTicket {
  if (!value || typeof value !== 'object' || Array.isArray(value)) return false;
  const row = value as Record<string, unknown>;
  return typeof row.eventId === 'string' && /^[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}$/i.test(row.eventId)
    && typeof row.site === 'string' && /^[a-z0-9.-]{1,253}$/.test(row.site)
    && (row.patternCode === 'LONG_BROWSE' || row.patternCode === 'BROWSER_SWITCHING')
    && typeof row.occurredAt === 'string' && !Number.isNaN(Date.parse(row.occurredAt))
    && (row.visitStartedAt === null || typeof row.visitStartedAt === 'number')
    && (row.responseId === null || (typeof row.responseId === 'string'
      && /^[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}$/i.test(row.responseId)))
    && ((row.choice === null && row.responseId === null && row.chosenAt === null)
      || ((row.choice === 'CONTINUE' || row.choice === 'TAKE_BREAK')
        && typeof row.responseId === 'string' && typeof row.chosenAt === 'string'
        && !Number.isNaN(Date.parse(row.chosenAt))))
    && typeof row.dismissed === 'boolean'
    && (row.isDemo === undefined || typeof row.isDemo === 'boolean');
}
async function saved(accountId: string): Promise<Saved> {
  const value: unknown = (await browser.storage.local.get(NUDGE_KEY))[NUDGE_KEY];
  if (!value || typeof value !== 'object' || Array.isArray(value)) return { accountId, tickets: [] };
  const row = value as Record<string, unknown>;
  return row.accountId === accountId && Array.isArray(row.tickets)
    ? { accountId, tickets: row.tickets.filter(validTicket) } : { accountId, tickets: [] };
}
function notificationId(eventId: string) { return `${PREFIX}${eventId}`; }
function eventIdFromNotification(id: string): string | null {
  return id.startsWith(PREFIX) ? id.slice(PREFIX.length) : null;
}
export async function visibleNudge(eventId: string): Promise<{ ticket: NudgeTicket; status: string } | null> {
  const { session, confirmation } = await authState();
  if (!session || confirmation) return null;
  const ticket = (await saved(session.user.id)).tickets.find(row => row.eventId === eventId);
  if (!ticket) return null;
  const stage = ticket.responseId ? await reflectionStage(session.user.id, ticket.responseId) : null;
  const status = !ticket.choice ? 'Choose what feels right for this moment'
    : stage === 'CONFIRMED' ? 'Saved on your phone'
      : 'Your choice is waiting for your phone';
  return { ticket, status };
}

export function offerNudges(accountId: string, events: BrowserPatternEvent[], activeSite: string | null,
    visitStartedAt: number | null, policy: NudgePolicy | null): Promise<void> {
  return offer(accountId, events, activeSite, visitStartedAt, policy, false).then(() => undefined);
}

/** An explicit demo request uses the normal interactive pause, without claiming real browsing occurred. */
export function offerDemoNudge(accountId: string, event: BrowserPatternEvent): Promise<boolean> {
  if (event.ruleVersion !== 'chrome-demo-1') return Promise.reject(new Error('Invalid demo event'));
  return offer(accountId, [event], event.app.site, null, null, true);
}

function offer(accountId: string, events: BrowserPatternEvent[], activeSite: string | null,
    visitStartedAt: number | null, policy: NudgePolicy | null, demo: boolean): Promise<boolean> {
  return serialize(async () => {
    const { session, confirmation } = await authState();
    if (!session || session.user.id !== accountId || confirmation) {
      if (demo) throw new Error('Connect and confirm this browser with Android first');
      return false;
    }
    const notificationsAllowed = await browser.notifications.getPermissionLevel()
      .then(level => level === 'granted', () => false);
    if (!demo && (!policy || !notificationsAllowed)) return false;
    const state = await saved(accountId);
    const cutoff = Date.now() - 7 * 24 * 60 * 60_000;
    state.tickets = state.tickets.filter(row => Date.parse(row.occurredAt) >= cutoff).slice(-99);
    if (demo) {
      for (const ticket of state.tickets.filter(row => !row.choice && !row.dismissed)) {
        await browser.notifications.clear(notificationId(ticket.eventId)).catch(() => undefined);
        ticket.dismissed = true;
      }
    }
    for (const event of events) {
      if ((!demo && !eligibleNudge(event, activeSite, policy))
          || state.tickets.some(row => row.eventId === event.id)) continue;
      if (state.tickets.some(row => !row.choice && !row.dismissed)) break;
      if (!demo && event.patternCode === 'LONG_BROWSE' && state.tickets.some(row => row.patternCode === 'LONG_BROWSE'
          && row.site === event.app.site && row.visitStartedAt === visitStartedAt)) continue;
      const ticket: NudgeTicket = { eventId: event.id, site: event.app.site,
        patternCode: event.patternCode, occurredAt: event.occurredAt, visitStartedAt,
        responseId: null, choice: null, chosenAt: null, dismissed: false, isDemo: demo };
      state.tickets.push(ticket);
      await browser.storage.local.set({ [NUDGE_KEY]: state });
      if (!notificationsAllowed) return false;
      try {
        await browser.notifications.create(notificationId(event.id), {
          type: 'basic', iconUrl: browser.runtime.getURL('/icon/128.png'),
          silent: true,
          title: demo ? 'Demo: A moment to choose' : 'A moment to choose',
          message: demo ? (event.patternCode === 'LONG_BROWSE'
            ? 'Sample Instagram browse: would a pause help right now?'
            : 'Sample rapid site switching: would a pause help right now?')
            : event.patternCode === 'LONG_BROWSE'
            ? `You have been on ${event.app.site} for a while. Is this how you want to spend this time?`
            : 'A quick switch between sites can be a habit. Would a pause help right now?',
          buttons: [{ title: 'Continue intentionally' }, { title: 'Take a break' }],
        });
        return true;
      } catch (error) {
        if (!demo) {
          state.tickets = state.tickets.filter(row => row.eventId !== event.id);
          await browser.storage.local.set({ [NUDGE_KEY]: state });
        }
        console.warn(`[ClemNudges] stage=show type=${error instanceof Error ? error.name : 'Unknown'}`);
      }
      break; // One gentle prompt per observation, even if several rules fired.
    }
    return false;
  });
}

export function chooseNudge(eventId: string, choice: NudgeChoice): Promise<void> {
  return serialize(async () => {
    const { session, confirmation } = await authState();
    if (!session || confirmation) throw new Error('Connect this browser first');
    const state = await saved(session.user.id);
    const ticket = state.tickets.find(row => row.eventId === eventId);
    if (!ticket) throw new Error('This pause is no longer available');
    if (!ticket.choice) {
      ticket.choice = choice;
      ticket.responseId = crypto.randomUUID();
      ticket.chosenAt = new Date().toISOString();
      await browser.storage.local.set({ [NUDGE_KEY]: state });
    }
    await browser.notifications.clear(notificationId(eventId)).catch(() => undefined);
    await saveResponse(ticket);
  });
}
async function saveResponse(ticket: NudgeTicket): Promise<void> {
  if (!ticket.responseId || !ticket.choice || !ticket.chosenAt) return;
  await createReflection({ recordType: 'NUDGE_RESPONSE', patternEventId: ticket.eventId,
    site: ticket.site, choice: ticket.choice }, ticket.responseId, ticket.chosenAt);
}
export function retryNudgeResponses(): Promise<void> {
  return serialize(async () => {
    const { session, confirmation } = await authState();
    if (!session || confirmation) return;
    const state = await saved(session.user.id);
    const recent = state.tickets.filter(row => Date.parse(row.occurredAt) >= Date.now() - 7 * 24 * 60 * 60_000);
    if (recent.length !== state.tickets.length)
      await browser.storage.local.set({ [NUDGE_KEY]: { accountId: session.user.id, tickets: recent } });
    for (const ticket of recent.filter(row => row.choice && row.responseId)) {
      if (ticket.responseId && await reflectionStage(session.user.id, ticket.responseId) === 'CONFIRMED') continue;
      try { await saveResponse(ticket); }
      catch (error) {
        console.warn(`[ClemNudges] stage=queue-response type=${error instanceof Error ? error.name : 'Unknown'}`);
        return;
      }
    }
  });
}
/** A worker restart can interrupt notification creation after saving the ticket. */
export function reconcileNudgeNotifications(): Promise<void> {
  return serialize(async () => {
    const { session } = await authState();
    if (!session) return;
    const state = await saved(session.user.id);
    const active = await browser.notifications.getAll();
    const next = state.tickets.map(row => !row.choice && !row.dismissed
      && !Object.hasOwn(active, notificationId(row.eventId)) ? { ...row, dismissed: true } : row);
    if (next.some((row, index) => row !== state.tickets[index]))
      await browser.storage.local.set({ [NUDGE_KEY]: { accountId: session.user.id, tickets: next } });
  });
}
export function dismissNudgeNotification(id: string): Promise<void> {
  return serialize(async () => {
    const eventId = eventIdFromNotification(id);
    if (!eventId) return;
    const { session } = await authState();
    if (!session) return;
    const state = await saved(session.user.id);
    state.tickets = state.tickets.map(row => row.eventId === eventId && !row.choice
      ? { ...row, dismissed: true } : row);
    await browser.storage.local.set({ [NUDGE_KEY]: state });
  });
}
export async function openNudgeNotification(id: string): Promise<void> {
  const eventId = eventIdFromNotification(id);
  if (!eventId) return;
  const { session } = await authState();
  if (!session || !(await saved(session.user.id)).tickets.some(row => row.eventId === eventId)) return;
  await browser.tabs.create({ url: `${browser.runtime.getURL('/pause.html')}?event=${encodeURIComponent(eventId)}` });
}
export async function chooseNudgeNotification(id: string, buttonIndex: number): Promise<void> {
  const eventId = eventIdFromNotification(id);
  if (!eventId || (buttonIndex !== 0 && buttonIndex !== 1)) return;
  try { await chooseNudge(eventId, buttonIndex === 0 ? 'CONTINUE' : 'TAKE_BREAK'); }
  finally { if (buttonIndex === 1) await openNudgeNotification(id); }
}
