# NorthStar ETRM MCP server (streamable HTTP on port 8001). Build from the repo root:
#   docker build -f deploy/docker/mcp-server.Dockerfile -t northstar/mcp-server:dev .
FROM python:3.12-slim
ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1 NS_DATA=/app/data MCP_HOST=0.0.0.0 MCP_PORT=8001
WORKDIR /app/modern
COPY modern/requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY data /app/data
COPY modern /app/modern
RUN useradd --uid 10001 --create-home appuser && chown -R appuser /app
USER 10001
EXPOSE 8001
CMD ["python", "-m", "northstar.ai.mcp_server", "--http"]
