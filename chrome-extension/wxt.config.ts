import { defineConfig } from 'wxt';

// See https://wxt.dev/api/reference/wxt/interfaces/inlineconfig.html
export default defineConfig({
  modules: ['@wxt-dev/module-react'],
  manifest: () => ({
    name: 'ClemenTime',
    description: 'Notice browser habits and connect them to your phone.',
    key: 'MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA8MZdNT1k2qHb4Fd4AOXdm49/ogLyWD7PLoCVtpfUNOwjhgwOSDoah+a2v5YFJ0ULAuSzXm/wzvkXDcPiXjN1JnRRJczs+cfckr4Gfiowf1hYKVxpwLwLYADphs0/icFD9LTJc7FpWwZuOGKE7tPcjTgnfofYdKlXvj/ZeBEaBW7xeABwD/FhZhN4EUykqV5OQ75yP9L0ix4//t9Iyv+PXJLUwqSO1xpA6pLxD/H/0DPVMOqxuLpsGV3eG2c00mElrDh3E6AoyU2ySsw3RM+6gEeoLCuFTsmidt2rCdFxhELrNWMPX4zo/LczH7vOLmWgB1RzEHVgkr9cvaX/6NK/AwIDAQAB',
    permissions: ['identity', 'storage', 'alarms', 'tabs', 'idle', 'notifications'],
    host_permissions: [`${new URL(import.meta.env.WXT_API_BASE_URL || 'http://127.0.0.1:8080').origin}/*`],
    oauth2: {
      client_id: '479632495818-tmogtigcu1k11p1c96e37n50p1qresve.apps.googleusercontent.com',
      scopes: ['openid', 'email'],
    },
  }),
});
