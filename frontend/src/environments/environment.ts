// Adresses vues par le navigateur. Elles sont les mêmes en développement et
// avec Docker : Keycloak publie toujours ses jetons sur localhost:8180, et la
// Gateway est le seul point d'entrée des API.
export const environment = {
  apiUrl: 'http://localhost:8080/api',
  keycloak: {
    url: 'http://localhost:8180',
    realm: 'gmao',
    clientId: 'gmao-front',
  },
};
