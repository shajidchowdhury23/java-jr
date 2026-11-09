# ---- build ----------------------------------------------------------------------------------------
    FROM node:20-alpine AS build
    WORKDIR /app
    COPY package.json package-lock.json ./
    RUN --mount=type=cache,target=/root/.npm npm ci
    COPY . .
    RUN npm run build
    
    # ---- run ------------------------------------------------------------------------------------------
    # nginx as an unprivileged user, listening on port 8080.
    FROM nginxinc/nginx-unprivileged:1.27-alpine
    COPY nginx/default.conf /etc/nginx/conf.d/default.conf
    COPY nginx/security-headers.conf /etc/nginx/snippets/security-headers.conf
    COPY --from=build /app/dist /usr/share/nginx/html
    EXPOSE 8080