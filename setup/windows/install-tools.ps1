# ETRM Unlocked - install the developer toolkit on Windows 10/11 (run PowerShell as Administrator)
#   Set-ExecutionPolicy -Scope Process Bypass; .\setup\windows\install-tools.ps1
# Re-running is safe: winget skips tools that are already installed.
$ErrorActionPreference = "Stop"

Write-Host "`n[1/3] WSL2 (needed by Docker Desktop)" -ForegroundColor Cyan
wsl --status 2>$null
if ($LASTEXITCODE -ne 0) { wsl --install --no-distribution; Write-Host "Reboot after this script finishes." -ForegroundColor Yellow }

Write-Host "`n[2/3] Developer tools via winget" -ForegroundColor Cyan
$tools = @(
  @{ id = "Git.Git";                         name = "Git" },
  @{ id = "EclipseAdoptium.Temurin.17.JDK";  name = "Java 17 (Temurin JDK)" },
  @{ id = "Python.Python.3.12";              name = "Python 3.12" },
  @{ id = "Microsoft.VisualStudioCode";      name = "VS Code" },
  @{ id = "Docker.DockerDesktop";            name = "Docker Desktop" },
  @{ id = "Microsoft.AzureCLI";              name = "Azure CLI" },
  @{ id = "Kubernetes.kubectl";              name = "kubectl" },
  @{ id = "Helm.Helm";                       name = "Helm" }
)
foreach ($t in $tools) {
  Write-Host "  -> $($t.name)"
  winget install --id $t.id --exact --silent --accept-package-agreements --accept-source-agreements
}

Write-Host "`n[3/3] VS Code extensions" -ForegroundColor Cyan
$code = "$env:LOCALAPPDATA\Programs\Microsoft VS Code\bin\code.cmd"
if (Test-Path $code) {
  foreach ($ext in "vscjava.vscode-java-pack","ms-python.python","ms-azuretools.vscode-docker","ms-kubernetes-tools.vscode-kubernetes-tools","ms-vscode.azurecli") {
    & $code --install-extension $ext --force | Out-Null
  }
}

Write-Host "`nDone. Close and reopen your terminal, start Docker Desktop once, then run:" -ForegroundColor Green
Write-Host "  python setup\check_env.py"
