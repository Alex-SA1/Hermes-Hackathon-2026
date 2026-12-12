import { flushRelayOutbox } from '../lib/relay';
import { flushPatternEvents, observeBrowser } from '../lib/tracking/collector';
import { receiveRelay } from '../lib/relay-inbox';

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
  browser.runtime.onMessage.addListener(message => {
    if (message && typeof message === 'object' && 'type' in message && message.type === 'dashboard-sync') {
      void receiveRelay().catch(report('popup-receive'));
    }
  });
});
