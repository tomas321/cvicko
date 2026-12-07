FROM python:3.15-slim

# tzdata kvôli správnemu času automatického reportu (TZ)
RUN apt-get update \
    && apt-get install -y --no-install-recommends tzdata \
    && rm -rf /var/lib/apt/lists/*

ENV PYTHONUNBUFFERED=1 \
    DB_PATH=/data/trening.db \
    TZ=Europe/Bratislava \
    PORT=8080

WORKDIR /app
COPY app ./app
COPY web ./web

RUN useradd --uid 1000 --create-home trening && mkdir -p /data && chown trening /data
USER trening
VOLUME /data
EXPOSE 8080

HEALTHCHECK --interval=60s --timeout=5s CMD python -c "import urllib.request; urllib.request.urlopen('http://127.0.0.1:8080/api/health')"

CMD ["python", "-m", "app.server"]
