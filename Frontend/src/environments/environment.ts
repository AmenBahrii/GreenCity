export const environment = {
  // Same address as the page: nginx (Docker) or proxy.conf.mjs (npm start) forwards it to the gateway
  apiBaseUrl: '/api/v1',
  keycloak: { url: 'http://localhost:8180', realm: 'greencity', clientId: 'greencity-frontend' },
};
