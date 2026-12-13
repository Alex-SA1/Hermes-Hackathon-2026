import { authState } from '../auth';
import { offerDemoNudge } from '../nudges/queue';
import { enqueueForAndroid } from '../relay';
import { demoPattern, type DemoTrigger } from './triggers';

/** Queue ciphertext for the approved phone before showing a local sample prompt. */
export async function triggerDemoPattern(trigger: DemoTrigger): Promise<{ notificationShown: boolean }> {
  const { session, confirmation } = await authState();
  if (!session || confirmation) throw new Error('Connect and confirm this browser with Android first');
  const event = demoPattern(trigger, crypto.randomUUID(), new Date().toISOString());
  await enqueueForAndroid(event);
  const notificationShown = await offerDemoNudge(session.user.id, event);
  await browser.tabs.create({ url: `${browser.runtime.getURL('/pause.html')}?event=${encodeURIComponent(event.id)}` });
  return { notificationShown };
}
