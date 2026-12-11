FROM node:22-alpine AS build
WORKDIR /app/frontend
COPY frontend/package*.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/index.html frontend/runner*.mjs ./
COPY frontend/src/ ./src/
COPY scenarios/ /app/scenarios/
RUN npm test && npm run build

FROM node:22-alpine
WORKDIR /app/frontend
COPY --from=build /app/frontend/dist/ ./dist/
COPY --from=build /app/frontend/runner.mjs ./
COPY --from=build /app/scenarios/ /app/scenarios/
ENV SKIM_LISTEN_HOST=0.0.0.0 SKIM_LISTEN_PORT=13000
USER node
EXPOSE 13000
CMD ["node", "runner.mjs"]
