# ==========================================================
# Production Dockerfile (Multi-Stage JDK 21)
# Builds and runs Lecturer Availability System on Railway
# ==========================================================

# Stage 1: Compile with JDK 21
FROM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /build

COPY lib ./lib
COPY src ./src

RUN mkdir -p bin && \
    javac --release 21 -encoding UTF-8 -cp "lib/*" -d bin src/*.java

# Stage 2: Minimal JRE 21 Runtime
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Create non-root user for security
RUN addgroup -S appgroup && adduser -S appuser -G appgroup

COPY --from=builder /build/bin ./bin
COPY lib ./lib
COPY web ./web
COPY database ./database

RUN chown -R appuser:appgroup /app
USER appuser

ENV PORT=8080
ENV AUTO_INIT_DB=true
ENV SEED_SAMPLE_DATA=false

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=15s --retries=3 \
    CMD sh -c "wget -qO- http://127.0.0.1:${PORT:-8080}/health >/dev/null || exit 1"

CMD ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-cp", "bin:lib/*", "Server"]
