# Deploy NorthStar: laptop → Docker → Kubernetes → Azure (Lessons 2-12)

| Step | Lesson | Where | Command (run from the repo root) |
|---|---|---|---|
| Install tools | 2 | Windows | `Set-ExecutionPolicy -Scope Process Bypass; .\setup\windows\install-tools.ps1` then `python setup\check_env.py` |
| Run the Java lab | 3 | Laptop | `build.bat` then `run.bat blotter` |
| Run the Python stack | 4 | Laptop | `cd modern && python -m venv .venv && .venv\Scripts\activate && pip install -r requirements.txt && python -m pytest -q` |
| Containers | 5 | Docker Desktop | `cd modern && docker compose up -d --build` → http://localhost:8000/docs, Kafka UI http://localhost:8080 |
| Local Kubernetes | 6 | Docker Desktop → Settings → Kubernetes → Enable | `kubectl apply -k deploy/k8s/overlays/local` then `kubectl -n northstar port-forward svc/position-api 8000:80` |
| Azure foundation | 7 | Cloud Shell / WSL / Git Bash | `bash deploy/azure/01-foundation.sh` |
| Container registry | 8 | Azure | `bash deploy/azure/02-acr.sh` |
| AKS cluster | 9 | Azure | `bash deploy/azure/03-aks.sh` |
| Deploy to AKS | 10 | Azure | `bash deploy/azure/04-deploy.sh` |
| Managed services | 11 | Azure | `export PG_PASSWORD='...'; bash deploy/azure/05-managed-services.sh` |
| Helm + CI/CD | 12 | GitHub + Azure | `helm lint deploy/helm/northstar`; `GITHUB_REPO=<owner>/<repo> bash deploy/azure/06-github-oidc.sh`; push to `main` |
| Clean up | any | Azure | `bash deploy/azure/99-cleanup.sh` (deletes the resource group) |

## Layout
```
setup/windows/install-tools.ps1   winget installs: Git, JDK 17, Python 3.12, VS Code, Docker Desktop, Azure CLI, kubectl, Helm
setup/check_env.py                verifies every tool is on PATH
deploy/docker/*.Dockerfile        Position API and MCP server images (non-root, layer-cached)
deploy/k8s/base                   namespace, config, Redis, Position API, MCP server (Kustomize base)
deploy/k8s/overlays/local         Docker Desktop: local images, 1 replica
deploy/k8s/overlays/aks           ACR images, HPA, LoadBalancer Service (lab only)
deploy/helm/northstar             the same platform as a Helm chart (values.yaml / values-aks.yaml)
deploy/azure/*.sh                 az CLI scripts: foundation, ACR, AKS, deploy, managed services, GitHub OIDC, cleanup
.github/workflows/deploy-aks.yml  test → az acr build → helm upgrade on AKS (OIDC login)
```

## Configuration switches (environment variables)
| Variable | Values | Meaning |
|---|---|---|
| `NS_MODE` | `local`, `docker`, `azure` | default wiring for bus and cache |
| `NS_BUS` | `memory`, `kafka` | override the event bus |
| `NS_CACHE` | `memory`, `redis` | override the cache |
| `REDIS_URL` | `redis://redis:6379/0`, `rediss://:<key>@<host>:10000/0` | container Redis or Azure Managed Redis (TLS) |
| `KAFKA_BOOTSTRAP` | `kafka:19092`, `<ns>.servicebus.windows.net:9093` | Kafka container or Event Hubs Kafka endpoint |
| `KAFKA_SASL_PASSWORD` | Event Hubs connection string | turns on SASL_SSL for Event Hubs |

## Costs and safety
- Everything lives in one resource group (`rg-nsetrm-lab`), so `99-cleanup.sh` removes it all.
- The AKS cluster uses the free tier with 1-3 `Standard_B2ms` nodes. Stop it when you're not using it: `az aks stop -g rg-nsetrm-lab -n aks-nsetrm-lab`.
- The `LoadBalancer` Service gives the API a public IP for the lab only. Lessons 37 and 42 put API Management and an ingress with TLS in front of it.
- Azure Cache for Redis is retiring, so these labs use **Azure Managed Redis** (`az redisenterprise`).
