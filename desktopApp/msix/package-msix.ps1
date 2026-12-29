# Keep this file ASCII-only. Windows PowerShell 5.1 reads a .ps1 without a BOM in the system ANSI
# codepage, so a non-ASCII character can turn into a curly quote on a CI runner and end a string
# early. The workflow runs this under 5.1 on purpose: System.Drawing is not available in pwsh 7.
<#
.SYNOPSIS
    Build the ZZZ Archive MSIX for the Microsoft Store.

.DESCRIPTION
    No MSI and no MSIX Packaging Tool:
      1. gradle :desktopApp:createDistributable -Pzzz.variant=Live  -> app-image (exe + bundled JRE)
      2. generate the Store tile PNGs from desktopLogo/Logo.png (512x512)
      3. stage app-image + Assets + AppxManifest.xml (version from zzz.version in gradle.properties)
         and run makepri -> resources.pri, which indexes the targetsize/unplated icon variants
      4. makeappx pack -> .msix
      5. optionally signtool sign, for a local sideload test only; the Store signs what it publishes.

    Output: desktopApp/build/msix/ZZZ-Archive-<version>.msix

    Needs the Windows SDK (makeappx.exe, makepri.exe) and, like any Live build, AES_KEY in
    local.properties.

.PARAMETER SkipBuild
    Reuse the existing app-image instead of running gradle createDistributable.

.PARAMETER Sign
    Sign the .msix with a self-signed certificate, for LOCAL sideload testing only.
    Needs -CertPath / -CertPassword, and -Publisher matching the certificate subject.

.PARAMETER CertPath
    Path to the .pfx used with -Sign.

.PARAMETER CertPassword
    Password of the .pfx used with -Sign.

.PARAMETER Publisher
    Override the manifest Identity Publisher (e.g. "CN=ZzzArchiveDev") so it matches a self-signed
    certificate. Omit for a Store build, which uses the committed value.

.EXAMPLE
    # Store build: unsigned, upload it to Partner Center
    ./package-msix.ps1

.EXAMPLE
    # Local sideload test with a self-signed certificate
    ./package-msix.ps1 -Sign -CertPath .\ZzzArchiveDev.pfx -CertPassword pw -Publisher "CN=ZzzArchiveDev"
#>
[CmdletBinding()]
param(
    [switch]$SkipBuild,
    [switch]$Sign,
    [string]$CertPath,
    [string]$CertPassword,
    [string]$Publisher
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing

$scriptDir   = $PSScriptRoot                                   # desktopApp/msix
$projectRoot = Split-Path (Split-Path $scriptDir -Parent) -Parent
$utf8NoBom   = New-Object System.Text.UTF8Encoding($false)

function Find-SdkTool([string]$name) {
    $roots = @(
        (Join-Path ${env:ProgramFiles(x86)} 'Windows Kits\10\bin'),
        (Join-Path $env:ProgramFiles 'Windows Kits\10\bin')
    )
    foreach ($root in $roots) {
        if (-not (Test-Path $root)) { continue }
        $versions = Get-ChildItem $root -Directory -ErrorAction SilentlyContinue |
            Where-Object { $_.Name -match '^\d+\.' } | Sort-Object { [version]$_.Name } -Descending
        foreach ($v in $versions) {
            $exe = Join-Path $v.FullName "x64\$name"
            if (Test-Path $exe) { return $exe }
        }
        $direct = Join-Path $root "x64\$name"
        if (Test-Path $direct) { return $direct }
    }
    return $null
}

$makeappx = Find-SdkTool 'makeappx.exe'
$makepri  = Find-SdkTool 'makepri.exe'
if (-not $makeappx -or -not $makepri) {
    throw @"
makeappx.exe / makepri.exe not found. Install the Windows SDK, then re-run:
  winget install --id Microsoft.WindowsSDK.10.0.26100
(or the Visual Studio Installer -> 'MSIX packaging tools' component)
"@
}

# The version comes from the same gradle.properties line every other platform reads.
$gradleProps = Join-Path $projectRoot 'gradle.properties'
$versionLine = Get-Content $gradleProps | Where-Object { $_ -match '^\s*zzz\.version\s*=' } | Select-Object -First 1
if (-not $versionLine) { throw "zzz.version not found in $gradleProps" }
$rawVersion = (($versionLine -split '=', 2)[1].Trim() -split '\s')[0]
if ($rawVersion -notmatch '^\d+\.\d+\.\d+$') { throw "zzz.version must look like 1.8.0 but was '$rawVersion'" }
$msixVersion = "$rawVersion.0"   # the Store reserves the 4th segment: it must be 0
Write-Host "Version: zzz.version=$rawVersion -> MSIX $msixVersion"

# jpackage names the app-image folder and the exe after the desktop packageName, which for a Live
# build is zzzPackageId from the version catalog.
$catalog = Join-Path $projectRoot 'gradle\libs.versions.toml'
$idLine = Get-Content $catalog | Where-Object { $_ -match '^\s*zzzPackageId\s*=' } | Select-Object -First 1
if (-not $idLine -or $idLine -notmatch '"([^"]+)"') { throw "zzzPackageId not found in $catalog" }
$packageName = $Matches[1]

$appImage = Join-Path $projectRoot "desktopApp\build\compose\binaries\main\app\$packageName"
if (-not $SkipBuild) {
    Write-Host 'Building app-image (gradle :desktopApp:createDistributable -Pzzz.variant=Live)...'
    # Gradle looks for settings.gradle.kts in the working directory only, so run from the repo root.
    Push-Location $projectRoot
    try {
        & (Join-Path $projectRoot 'gradlew.bat') ':desktopApp:createDistributable' '-Pzzz.variant=Live'
    } finally {
        Pop-Location
    }
    if ($LASTEXITCODE -ne 0) { throw "gradle createDistributable failed ($LASTEXITCODE)" }
}
if (-not (Test-Path (Join-Path $appImage "$packageName.exe"))) {
    throw "app-image not found at $appImage (run without -SkipBuild first)"
}

$outDir  = Join-Path $projectRoot 'desktopApp\build\msix'
$staging = Join-Path $outDir 'staging'
if (Test-Path $staging) { Remove-Item $staging -Recurse -Force }
New-Item -ItemType Directory -Path $staging -Force | Out-Null
Write-Host 'Staging app-image...'
Copy-Item (Join-Path $appImage '*') -Destination $staging -Recurse -Force

# Tile assets from the 512x512 source icon. No upscaling: the source is at least as large as every
# square target, and the wide tile and splash screen centre it without stretching.
$assets = Join-Path $staging 'Assets'
New-Item -ItemType Directory -Path $assets -Force | Out-Null
$srcIconPath = Join-Path $scriptDir '..\desktopLogo\Logo.png'
$srcIcon = New-Object System.Drawing.Bitmap((Resolve-Path $srcIconPath).Path)

function New-Tile([int]$w, [int]$h, [string]$file) {
    $bmp = New-Object System.Drawing.Bitmap($w, $h)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::HighQuality
    $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $g.Clear([System.Drawing.Color]::Transparent)
    $side = [Math]::Min($w, $h)
    $g.DrawImage($srcIcon, [int](($w - $side) / 2), [int](($h - $side) / 2), $side, $side)
    $g.Dispose()
    $bmp.Save((Join-Path $assets $file), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
}

Write-Host 'Generating tile assets...'
New-Tile 50  50  'StoreLogo.png'
New-Tile 44  44  'Square44x44Logo.png'
New-Tile 71  71  'Square71x71Logo.png'
New-Tile 150 150 'Square150x150Logo.png'
New-Tile 310 310 'Square310x310Logo.png'
New-Tile 310 150 'Wide310x150Logo.png'
New-Tile 620 300 'SplashScreen.png'

# The taskbar and Start menu take their small icon from the unplated variants. Without them Windows
# draws Square44x44Logo on a plate of BackgroundColor, and "transparent" falls back to the user's
# accent colour. The variants only count once resources.pri indexes them (the PRI step below).
foreach ($size in 16, 24, 32, 48, 256) {
    New-Tile $size $size "Square44x44Logo.targetsize-$size.png"
    New-Tile $size $size "Square44x44Logo.targetsize-${size}_altform-unplated.png"
    New-Tile $size $size "Square44x44Logo.targetsize-${size}_altform-lightunplated.png"
}
$srcIcon.Dispose()

# Manifest: inject the version and the exe name, plus an optional Publisher override.
# Read and write as UTF-8 explicitly: Get-Content in 5.1 would use the ANSI codepage.
$manifestText = [System.IO.File]::ReadAllText((Join-Path $scriptDir 'AppxManifest.xml'), $utf8NoBom)
$manifestText = $manifestText.Replace('@VERSION@', $msixVersion).Replace('@EXECUTABLE@', "$packageName.exe")
if ($Publisher) {
    # Only <Identity Publisher="..."> matches. The instance method takes a count; the static
    # [regex]::Replace would bind a 4th int argument as RegexOptions instead.
    $manifestText = ([regex]'Publisher="[^"]*"').Replace($manifestText, "Publisher=`"$Publisher`"", 1)
    Write-Host "Publisher overridden -> $Publisher"
}
[System.IO.File]::WriteAllText((Join-Path $staging 'AppxManifest.xml'), $manifestText, $utf8NoBom)

# The icon variants are expressed as file-name qualifiers (targetsize / altform), and a qualifier
# only means something once resources.pri has indexed it. The PRI is built from a directory that
# holds nothing but a copy of Assets: makepri indexes every file under its project root, and the
# bundled JRE alone is thousands of files. Config and output sit outside that root for the same
# reason, with the manifest passed through /mn.
$priSrc = Join-Path $outDir 'pri-src'
if (Test-Path $priSrc) { Remove-Item $priSrc -Recurse -Force }
New-Item -ItemType Directory -Path $priSrc -Force | Out-Null
Copy-Item $assets -Destination $priSrc -Recurse -Force
$priConfig = Join-Path $outDir 'priconfig.xml'
$priFile   = Join-Path $outDir 'resources.pri'
Write-Host 'Generating resources.pri...'
& $makepri createconfig /cf $priConfig /dq 'en-US' /o
if ($LASTEXITCODE -ne 0) { throw "makepri createconfig failed ($LASTEXITCODE)" }
& $makepri new /pr $priSrc /cf $priConfig /mn (Join-Path $staging 'AppxManifest.xml') /of $priFile /o
if ($LASTEXITCODE -ne 0) { throw "makepri new failed ($LASTEXITCODE)" }
Copy-Item $priFile -Destination $staging -Force

$outMsix = Join-Path $outDir "ZZZ-Archive-$msixVersion.msix"
Write-Host "Packing -> $outMsix"
& $makeappx pack /d $staging /p $outMsix /o
if ($LASTEXITCODE -ne 0) { throw "makeappx failed ($LASTEXITCODE)" }

if ($Sign) {
    if (-not $CertPath) { throw '-Sign needs -CertPath / -CertPassword.' }
    $signtool = Find-SdkTool 'signtool.exe'
    if (-not $signtool) { throw 'signtool.exe not found (install the Windows SDK).' }
    Write-Host 'Signing...'
    & $signtool sign /fd SHA256 /a /f $CertPath /p $CertPassword $outMsix
    if ($LASTEXITCODE -ne 0) { throw "signtool failed ($LASTEXITCODE)" }
}

Write-Host ''
Write-Host "Done: $outMsix" -ForegroundColor Green
if (-not $Sign) {
    Write-Host 'Unsigned: upload this to Partner Center, the Store signs it.' -ForegroundColor Green
}
