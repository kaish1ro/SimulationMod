param([string]$MinecraftDirectory = (Join-Path $env:APPDATA '.minecraft'))
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$mc = (Resolve-Path -LiteralPath $MinecraftDirectory).Path
$srg = (Get-ChildItem "$mc/libraries/net/minecraft/client/1.20.1-*/*srg.jar" | Select-Object -First 1).FullName
if (!$srg) { throw 'Minecraft Forge 1.20.1 client library missing' }
$libs = foreach ($v in @('1.20.1','1.20.1-forge-47.4.10')) {
    $profile = Get-Content -Raw -LiteralPath "$mc/versions/$v/$v.json" | ConvertFrom-Json
    foreach ($dep in $profile.libraries) {
        if ($dep.downloads.artifact.path) {
            $file = Join-Path "$mc/libraries" $dep.downloads.artifact.path
            if (Test-Path -LiteralPath $file) { $file }
        }
    }
}
$deps = @(@($srg) + $libs | Select-Object -Unique)
$cp = $deps -join ';'
$build = Join-Path $root ('build/replay-' + [guid]::NewGuid().ToString('N'))
$classes = Join-Path $build classes
$tests = Join-Path $build tests
$null = New-Item -ItemType Directory -Path $classes,$tests
& javac -proc:none --release 17 -encoding UTF-8 -cp $cp -d $classes "$root/ReplayMode.java" "$root/ReplayFiles.java" "$root/ReplayWindow.java"
if ($LASTEXITCODE) { throw 'Replay compilation failed' }
& javac -proc:none --release 17 -encoding UTF-8 -cp "$classes;$cp" -d $tests "$root/ReplayFilesTest.java" "$root/ReplayCopyTest.java"
if ($LASTEXITCODE) { throw 'Replay test compilation failed' }
# Reference the installed game libraries, without packaging them.
$urls = ($deps | ForEach-Object { ([Uri]::new($_)).AbsoluteUri }) -join ' '
$manifest = Join-Path $build MANIFEST.MF
$lines = "Manifest-Version: 1.0`r`nMain-Class: com.eternity.simulation.village.ReplayWindow`r`n"
$lines += ("Class-Path: " + $urls) -replace '(.{68})(?=.)', "`$1`r`n "
[IO.File]::WriteAllText($manifest, $lines + "`r`n`r`n", [Text.Encoding]::ASCII)
$output = Join-Path $build 'CopperFord.jar'
& jar --create --file $output --manifest $manifest -C $classes .
if ($LASTEXITCODE) { throw 'Replay packaging failed' }
Push-Location $root
try {
    & java -Xverify:all -cp "$tests;$output" com.eternity.simulation.village.ReplayFilesTest
    if ($LASTEXITCODE) { throw 'Replay safety tests failed' }
} finally { Pop-Location }
Write-Output "ARTIFACT=$output"
