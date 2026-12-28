# Interface compilée, servie par nginx sur le port 4200 (adresse connue de Keycloak et de la Gateway)
FROM node:24-alpine AS compilation
WORKDIR /src
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci --no-audit --no-fund
COPY . .
RUN npm run build

FROM nginx:1.29-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=compilation /src/dist/gmao-front/browser /usr/share/nginx/html
EXPOSE 4200
