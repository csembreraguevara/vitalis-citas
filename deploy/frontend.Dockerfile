# =====================================================================
# Imagen de producción del frontend (Angular 22 servido por nginx)
# Etapa 1: ng build genera los archivos estáticos optimizados.
# Etapa 2: nginx los sirve y reenvía /api a la API (mismo origen, sin CORS).
# =====================================================================
FROM node:22 AS build
WORKDIR /src
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npx ng build --configuration production

FROM nginx:1.27-alpine
COPY --from=build /src/dist/vitalis-citas-web/browser /usr/share/nginx/html
# nginx.conf vive en deploy/ (contexto adicional "deploy" definido en docker-compose.yml).
COPY --from=deploy nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=deploy cabeceras-seguridad.conf /etc/nginx/snippets/cabeceras-seguridad.conf
EXPOSE 80
HEALTHCHECK --interval=15s --timeout=5s --retries=5 CMD wget -qO- http://127.0.0.1/ >/dev/null || exit 1
