import { flushRelayOutbox } from '../lib/relay';

export default defineBackground(() => {
  // Content scripts added for later features must never read the local session or pairing secret.
  void browser.storage.local.setAccessLevel({ accessLevel: 'TRUSTED_CONTEXTS' });
  void browser.alarms.create('relay-retry', { periodInMinutes: 1 });
  browser.alarms.onAlarm.addListener(alarm => {
    if (alarm.name === 'relay-retry') void flushRelayOutbox().catch(() => undefined);
  });
  void flushRelayOutbox().catch(() => undefined);
});
