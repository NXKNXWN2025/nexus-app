# Nexus Payment Gateway — Cloud Run / Docker

FROM node:20-alpine AS base
WORKDIR /app

# Dependencias
COPY package.json package-lock.json ./
RUN npm ci --omit=dev

# Prisma client
COPY prisma ./prisma
RUN npx prisma generate

# Código fuente
COPY src ./src

ENV NODE_ENV=production
ENV PORT=8080
EXPOSE 8080

# Sincroniza esquema y arranca (Cloud Run usa PORT=8080)
CMD ["sh", "-c", "npx prisma db push --skip-generate && node src/server.js"]
