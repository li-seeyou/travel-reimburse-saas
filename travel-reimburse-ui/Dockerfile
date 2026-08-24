# syntax=docker/dockerfile:1
FROM node:18-alpine AS build
WORKDIR /app
ENV NODE_OPTIONS=--max-old-space-size=768
COPY package.json package-lock.json ./
RUN npm config set registry https://registry.npmmirror.com && (npm ci || npm install --no-audit --no-fund)
COPY . .
RUN npm run build

FROM nginx:alpine
ENV TZ=Asia/Shanghai
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
