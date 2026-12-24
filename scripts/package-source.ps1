# Run from the repository root. Package reviewed source paths, never the working directory wholesale.
param([string]$OutputDirectory = 'releases')
$ErrorActionPreference = 'Stop'
$version = (Get-Content VERSION -Raw).Trim()
if ($version -notmatch '^v\d+\.\d+\.\d+(-rc\.\d+)?$') { throw 'Invalid VERSION' }
$name = "EventPass-$version"
$directory = New-Item -ItemType Directory -Path $OutputDirectory -Force
$archive = Join-Path $directory.FullName "$name.zip"
if ((Test-Path $archive) -or (Test-Path "$archive.sha256")) { throw 'Choose an empty destination or a new version' }

$files = @(git -c core.quotePath=false ls-files -- api-gateway booking-service event-service user-service eureka-server frontend deployment init-scripts scripts docs .env.production.example .gitignore .gitattributes docker-compose.db.yml docker-compose.prod.yml README.md DEPLOYMENT.md plan.md)
if ($LASTEXITCODE -or !$files.Count) { throw 'Run in the source Git repository' }
$files += @('VERSION', 'docs/BAN-GIAO.md', 'scripts/package-source.ps1', 'scripts/payment-demo/load.mjs',
    'scripts/payment-demo/regression-account.mjs', 'scripts/payment-demo/regression-api.mjs',
    'scripts/payment-demo/regression-lifecycle.mjs', 'scripts/payment-demo/regression-ui.mjs',
    'docs/evidence/12.3/load.json')
$files += @('admin-wizard-preview','desktop-event','desktop-home-empty','desktop-home-error','desktop-home-filter',
    'desktop-home-loading','desktop-login','desktop-public-banner','desktop-register','mobile-confirmation',
    'mobile-ticket-selection') | ForEach-Object { "docs/evidence/12.2/$_.png" }
$files = $files | Sort-Object -Unique
foreach ($file in $files) {
    if ($file -match '(^|/)(\.git|node_modules|dist|target|\.env(?!\.production\.example$))(/|$|\.)|\.local(\.|$)|\.(pem|key|pfx|dump|log|zip|jar)$|SPEC-DRIVEN-DEVELOPMENT|(^|/)\.\.(/|$)') { throw "Review excluded path $file" }
    if (!(Test-Path -LiteralPath $file -PathType Leaf) -or ((Get-Item -Force -LiteralPath $file).Attributes -band [IO.FileAttributes]::ReparsePoint)) { throw "Invalid file $file" }
}
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [IO.Compression.ZipFile]::Open($archive, [IO.Compression.ZipArchiveMode]::Create)
try {
    foreach ($file in $files) {
        $entry = $zip.CreateEntry("$name/$file")
        $entry.LastWriteTime = [DateTimeOffset]::new(2000,1,1,0,0,0,[TimeSpan]::Zero)
        $inputFile = [IO.File]::OpenRead((Resolve-Path -LiteralPath $file).Path)
        try {
            $output = $entry.Open()
            try { $inputFile.CopyTo($output) } finally { $output.Dispose() }
        } finally { $inputFile.Dispose() }
    }
} finally { $zip.Dispose() }
$hash = (Get-FileHash -Algorithm SHA256 -LiteralPath $archive).Hash.ToLowerInvariant()
Set-Content -Encoding ascii -LiteralPath "$archive.sha256" -Value "$hash  $name.zip"
Write-Output "$($files.Count) files, SHA256 $hash"
