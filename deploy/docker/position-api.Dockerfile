# NorthStar Position API (FastAPI). Build from the repo root:
#   docker build -f deploy/docker/position-api.Dockerfile -t northstar/position-api:dev .
FROM python:3.12-slim

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1 \
    NS_DATA=/app/data

WORKDIR /app/modern

# 1. dependencies first, so code changes don't reinstall them (layer caching)
COPY modern/requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

# 2. the lab data and code
COPY data /app/data
COPY modern /app/modern

# 3. never run as root
RUN useradd --uid 10001 --create-home appuser && chown -R appuser /app
USER 10001

EXPOSE 8000
CMD ["uvicorn", "northstar.api:app", "--host", "0.0.0.0", "--port", "8000"]
