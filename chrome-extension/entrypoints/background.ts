import { flushRelayOutbox } from '../lib/relay';
import { flushPatternEvents, observeBrowser } from '../lib/tracking/collector';
import { receiveRelay } from '../lib/relay-inbox';
import { createProgressAction, flushProgressActions } from '../lib/actions/queue';
import { createReflection, flushReflections } from '../lib/reflection/queue';
import { chooseNudge, chooseNudgeNotification, dismissNudgeNotification,
  openNudgeNotification, reconcileNudgeNotifications, retryNudgeResponses } from '../lib/nudges/queue';
import { triggerDemoPattern } from '../lib/demo/queue';

export default defineBackground(() => {
  const report = (stage: string) => (error: unknown) => {
    console.warn(`[ClemTracking] stage=${stage} type=${error instanceof Error ? error.name : 'Unknown'}`);
  };
  // Content scripts added for later features must never read the local session or pairing secret.
  void browser.storage.local.setAccessLevel({ accessLevel: 'TRUSTED_CONTEXTS' });
  void browser.alarms.create('relay-retry', { periodInMinutes: 1 });
  browser.alarms.onAlarm.addListener(alarm => {
    if (alarm.name === 'relay-retry') {
      void flushRelayOutbox().catch(report('relay-retry'));
      void observeBrowser().catch(report('alarm-observation'));
      void receiveRelay().catch(report('alarm-receive'));
      void flushProgressActions().catch(report('alarm-actions'));
      void flushReflections().catch(report('alarm-reflections'));
      void retryNudgeResponses().catch(report('alarm-nudge-responses'));
      void reconcileNudgeNotifications().catch(report('alarm-nudge-notifications'));
    }
  });
  browser.tabs.onActivated.addListener(() => { void observeBrowser().catch(report('tab-activated')); });
  browser.tabs.onUpdated.addListener((_id, change, tab) => {
    if (tab.active && change.url) void observeBrowser().catch(report('tab-updated'));
  });
  browser.tabs.onRemoved.addListener(() => { void observeBrowser().catch(report('tab-removed')); });
  browser.windows.onFocusChanged.addListener(() => { void observeBrowser().catch(report('focus-changed')); });
  browser.idle.onStateChanged.addListener(() => { void observeBrowser().catch(report('idle-changed')); });
  void flushRelayOutbox().catch(report('startup-relay'));
  void flushPatternEvents().catch(report('startup-patterns'));
  void observeBrowser().catch(report('startup-observation'));
  void receiveRelay().catch(report('startup-receive'));
  void flushProgressActions().catch(report('startup-actions'));
  void flushReflections().catch(report('startup-reflections'));
  void retryNudgeResponses().catch(report('startup-nudge-responses'));
  void reconcileNudgeNotifications().catch(report('startup-nudge-notifications'));
  browser.notifications.onClicked.addListener(id => {
    void openNudgeNotification(id).catch(report('open-nudge'));
  });
  browser.notifications.onButtonClicked.addListener((id, index) => {
    void chooseNudgeNotification(id, index).catch(report('choose-nudge'));
  });
  browser.notifications.onClosed.addListener(id => {
    void dismissNudgeNotification(id).catch(report('dismiss-nudge'));
  });
  browser.runtime.onMessage.addListener(message => {
    if (message && typeof message === 'object' && 'type' in message && message.type === 'dashboard-sync') {
      void receiveRelay().catch(report('popup-receive'));
      void flushReflections().catch(report('popup-reflections'));
      void flushRelayOutbox().catch(report('popup-relay'));
    }
    if (message && typeof message === 'object' && 'type' in message && message.type === 'progress-action') {
      return createProgressAction('action' in message ? message.action : null)
        .then(id => ({ ok: true, id }), error => ({ ok: false,
          error: error instanceof Error ? error.message : 'Could not save this action' }));
    }
    if (message && typeof message === 'object' && 'type' in message && message.type === 'reflection-write') {
      return createReflection('reflection' in message ? message.reflection : null)
        .then(id => ({ ok: true, id }), error => ({ ok: false,
          error: error instanceof Error ? error.message : 'Could not save this reflection' }));
    }
    if (message && typeof message === 'object' && 'type' in message && message.type === 'reflection-retry') {
      return flushReflections().then(() => flushRelayOutbox())
        .then(() => ({ ok: true }), error => ({ ok: false,
          error: error instanceof Error ? error.message : 'Could not send your saved reflections' }));
    }
    if (message && typeof message === 'object' && 'type' in message && message.type === 'nudge-choice') {
      const eventId = 'eventId' in message ? message.eventId : null;
      const choice = 'choice' in message ? message.choice : null;
      if (typeof eventId !== 'string' || (choice !== 'CONTINUE' && choice !== 'TAKE_BREAK'))
        return Promise.resolve({ ok: false, error: 'Invalid pause choice' });
      return chooseNudge(eventId, choice).then(() => ({ ok: true }), error => ({ ok: false,
        error: error instanceof Error ? error.message : 'Could not save your choice' }));
    }
    if (message && typeof message === 'object' && 'type' in message && message.type === 'demo-trigger') {
      const trigger = 'trigger' in message ? message.trigger : null;
      if (trigger !== 'LONG_BROWSE' && trigger !== 'BROWSER_SWITCHING')
        return Promise.resolve({ ok: false, error: 'Invalid demo trigger' });
      return triggerDemoPattern(trigger).then(result => ({ ok: true, ...result }), error => ({ ok: false,
        error: error instanceof Error ? error.message : 'Could not queue the demo pattern' }));
    }
  });
});
