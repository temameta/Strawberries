$ErrorActionPreference = "Stop"

$JenkinsDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$HostWorkspace = Join-Path $JenkinsDir "workspace"
New-Item -ItemType Directory -Force -Path $HostWorkspace | Out-Null
$HostPath = (Resolve-Path $HostWorkspace).Path

# Docker Desktop (Windows) exposes host drives to its Linux VM at
# /run/desktop/mnt/host/<drive>/<path>. Inside Jenkins the workspace must be
# mounted at the same path that the Docker daemon sees, otherwise bind mounts
# in docker-compose.yml (./infra, ./runtime-logs) cannot be resolved.
if ($HostPath -match '^([A-Za-z]):\\(.*)$') {
    $Drive = $Matches[1].ToLower()
    $Rest = $Matches[2].Replace('\', '/')
    $ContainerPath = "/run/desktop/mnt/host/$Drive/$Rest"
} else {
    $ContainerPath = $HostPath.Replace('\', '/')
}

$env:JENKINS_WORKSPACE_HOST_PATH = $HostPath
$env:JENKINS_WORKSPACE_CONTAINER_PATH = $ContainerPath

Write-Host "Workspace (host):      $HostPath"
Write-Host "Workspace (container): $ContainerPath"

docker compose -f (Join-Path $JenkinsDir "docker-compose.yml") up -d --build
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

$AdminId = if ($env:JENKINS_ADMIN_ID) { $env:JENKINS_ADMIN_ID } else { "admin" }
$AdminPassword = if ($env:JENKINS_ADMIN_PASSWORD) { $env:JENKINS_ADMIN_PASSWORD } else { "strawberries" }

Write-Host ""
Write-Host "Jenkins URL: http://localhost:8088"
Write-Host "Login:       $AdminId / $AdminPassword"
Write-Host "Open the 'strawberries-deploy' job and press 'Build Now'."
