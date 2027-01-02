<#
.SYNOPSIS
  Safe rollback / kill-switch helper for Cadence Music forced updates (`web-share/updates/latest.json`).

.DESCRIPTION
  Restores a known-good release manifest (or marks the current release `yanked: true` with `forceUpdate: false`),
  validates JSON syntax, verifies the target `apkUrl` returns HTTP 200/302 before writing, and prints the exact
  git commit/push command for `web-share/updates/latest.json` only (never pushes automatically).

.EXAMPLE
  .\rollback-release.ps1 -YankCurrent -WhatIf
  .\rollback-release.ps1 -FromGitRef "HEAD~1"
  .\rollback-release.ps1 -VersionName "1.4.24" -VersionCode 185 -ApkUrl "https://github.com/ShivanshSingh158/cadence/releases/download/v1.4.24/cadence-music-v1.4.24-v123.apk" -Sha256 "<sha256>" -SizeMb "42.3"
#>
[CmdletBinding(SupportsShouldProcess = $true)]
param(
  [switch]$YankCurrent,
  [string]$FromGitRef,
  [string]$VersionName,
  [int]$VersionCode,
  [string]$ApkUrl,
  [string]$Sha256,
  [string]$SizeMb
)

$ErrorActionPreference = "Stop"
$RepoRoot = Resolve-Path (Join-Path $PSScriptRoot "..\..")
$ManifestPath = Join-Path $RepoRoot "web-share\updates\latest.json"

if (-not (Test-Path $ManifestPath)) {
  throw "Manifest not found at $ManifestPath"
}

$Current = Get-Content $ManifestPath -Raw | ConvertFrom-Json

if ($YankCurrent) {
  $Current | Add-Member -NotePropertyName "yanked" -NotePropertyValue $true -Force
  $Current.forceUpdate = $false
  $Current.minSupportedVersionCode = 0
  $NextJson = $Current | ConvertTo-Json -Depth 10
} elseif ($FromGitRef) {
  $RawPrev = git -C $RepoRoot show "${FromGitRef}:web-share/updates/latest.json"
  if ($LASTEXITCODE -ne 0 -or [string]::IsNullOrWhiteSpace($RawPrev)) {
    throw "Could not read web-share/updates/latest.json from git ref '$FromGitRef'"
  }
  $PrevObj = $RawPrev | ConvertFrom-Json
  $PrevObj.forceUpdate = $false
  $NextJson = $PrevObj | ConvertTo-Json -Depth 10
  $ApkUrl = $PrevObj.apkUrl
} elseif ($VersionName -and $VersionCode -gt 0 -and $ApkUrl) {
  $safeMin = [Math]::Min([int]($Current.minSupportedVersionCode), $VersionCode)
  if ($safeMin -lt 0) { $safeMin = 0 }
  $Obj = [ordered]@{
    latestVersionName       = $VersionName
    latestVersionCode       = $VersionCode
    minSupportedVersionCode = $safeMin
    forceUpdate             = $false
    yanked                  = $false
    releaseDate             = (Get-Date -Format "yyyy-MM-dd")
    sizeMb                  = if ($SizeMb) { $SizeMb } else { $Current.sizeMb }
    apkUrl                  = $ApkUrl
    sha256                  = if ($Sha256) { $Sha256.ToLowerInvariant() } else { "" }
    title                   = "Update available"
    message                 = "Rollback to stable Cadence Music v$VersionName."
    changelog               = @(@{ title = "Rollback"; items = @("Restored stable build v$VersionName.") })
  }
  $NextJson = $Obj | ConvertTo-Json -Depth 10
} else {
  throw "Specify -YankCurrent, -FromGitRef <ref>, or (-VersionName, -VersionCode, -ApkUrl)."
}

# Validate JSON strictly
$Parsed = $NextJson | ConvertFrom-Json

# Verify target apkUrl responds HTTP 200/302 (skip only when yanking current broken release)
if (-not $YankCurrent) {
  if (-not $Parsed.apkUrl -or -not $Parsed.apkUrl.StartsWith("https://")) {
    throw "Refusing rollback: apkUrl must be a valid https:// URL."
  }
  $status = 0
  try {
    $req = [System.Net.HttpWebRequest]::Create($Parsed.apkUrl)
    $req.Method = "HEAD"
    $req.AllowAutoRedirect = $false
    $req.Timeout = 10000
    $resp = [System.Net.HttpWebResponse]$req.GetResponse()
    $status = [int]$resp.StatusCode
    $resp.Close()
  } catch [System.Net.WebException] {
    if ($_.Exception.Response -ne $null) {
      $status = [int]$_.Exception.Response.StatusCode
      $_.Exception.Response.Close()
    }
  }
  if ($status -notin 200, 301, 302, 303, 307, 308) {
    throw "Refusing rollback: apkUrl returned HTTP $status (expected 200 or 302)."
  }
  Write-Host "Verified apkUrl HTTP $status : $($Parsed.apkUrl)" -ForegroundColor Green
}

if ($PSCmdlet.ShouldProcess($ManifestPath, "Write rollback latest.json")) {
  # Write UTF-8 WITHOUT BOM so strict JSON parsers never choke on PowerShell 5.1 BOM bytes.
  [System.IO.File]::WriteAllText($ManifestPath, $NextJson, [System.Text.UTF8Encoding]::new($false))
  Write-Host "Updated $ManifestPath" -ForegroundColor Green
  Write-Host ""
  Write-Host "Next step (commit ONLY latest.json and push to main):" -ForegroundColor Cyan
  Write-Host "  git add web-share/updates/latest.json"
  Write-Host "  git commit -m 'chore(updates): rollback latest.json'"
  Write-Host "  git push origin main"
}
