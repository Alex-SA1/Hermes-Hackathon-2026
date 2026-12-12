export default defineBackground(() => {
  // Content scripts added for later features must never read the local session or pairing secret.
  void browser.storage.local.setAccessLevel({ accessLevel: 'TRUSTED_CONTEXTS' });
});
