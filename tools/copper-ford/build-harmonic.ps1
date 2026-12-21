param(
    [string]$MinecraftDirectory = (Join-Path $env:APPDATA '.minecraft'),
    [string]$Jdk = 'C:\Program Files\Java\jdk-22'
)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$mc = (Resolve-Path -LiteralPath $MinecraftDirectory).Path
$lib = Join-Path $mc 'libraries'
$base = Join-Path $root 'release/simulation-0.1.0.jar'
if ((Get-FileHash -LiteralPath $base).Hash -ne '16F8424499BBA36E8A9F906A1A741A3E631F29A74A2B82F8AF05F25A049A82E6') {
    throw 'Expected the Copper Ford release with the closed south wall.'
}
$build = Join-Path $root ('build/harmonic-' + [guid]::NewGuid().ToString('N'))
$classes = Join-Path $build 'classes'
$tests = Join-Path $build 'tests'
$null = New-Item -ItemType Directory -Path $classes,$tests -Force
$paths = foreach ($version in @('1.20.1', '1.20.1-forge-47.4.10')) {
    $profile = Get-Content -Raw -LiteralPath "$mc/versions/$version/$version.json" | ConvertFrom-Json
    foreach ($dependency in $profile.libraries) {
        if ($dependency.downloads.artifact.path) {
            $file = Join-Path $lib $dependency.downloads.artifact.path
            if (Test-Path -LiteralPath $file) { $file }
        }
    }
}
$srg = (Get-ChildItem "$lib/net/minecraft/client/1.20.1-*/*srg.jar" | Select-Object -First 1).FullName
$forge = (Get-ChildItem "$lib/net/minecraftforge/forge/1.20.1-47.4.10/*universal.jar" | Select-Object -First 1).FullName
if (!$srg -or !$forge) { throw 'Minecraft/Forge libraries are missing.' }
$asm = @(Get-ChildItem "$lib/org/ow2/asm/*/9.8/*.jar" | ForEach-Object FullName)
$deps = @($srg,$forge) + $asm + $paths
$cp = (@($base) + $deps | Select-Object -Unique) -join ';'
$javac = Join-Path $Jdk 'bin/javac.exe'
$java = Join-Path $Jdk 'bin/java.exe'
$jar = Join-Path $Jdk 'bin/jar.exe'
& $javac -proc:none --release 17 -encoding UTF-8 -cp $cp -d $classes "$root/PlotVillageTerrain.java" "$root/HarmonicVerge.java" "$root/ReplayMode.java" "$root/VergeSprings.java" "$root/VergeRelief.java" "$root/VergeBand.java" "$root/PlotVillageLandscape.java" "$root/PlotVillageCleanup.java"
if ($LASTEXITCODE) { throw 'Terrain compilation failed.' }
& $javac -proc:none --release 17 -encoding UTF-8 -cp "$classes;$cp" -d $tests "$root/HarmonicVergeTest.java" "$root/NaturalVergeTest.java" "$root/VerifyPlotJar.java" "$root/ReplayStateTest.java" "$root/VergeSpringsTest.java" "$root/VergeReliefTest.java" "$root/VergeShelfTest.java" "$root/VergeSlotTest.java" "$root/VergeBandTest.java" "$root/VergeContourTest.java"
if ($LASTEXITCODE) { throw 'Verifier compilation failed.' }
& $java -Xverify:all -cp "$tests;$classes" com.eternity.simulation.village.HarmonicVergeTest
if ($LASTEXITCODE) { throw 'Solver test failed.' }
$output = Join-Path $build 'simulation-0.1.0.jar'
Copy-Item -LiteralPath $base -Destination $output
& $jar --update --file $output -C $classes .
if ($LASTEXITCODE) { throw 'Jar update failed.' }
& $java -Xverify:all -cp "$tests;$output" com.eternity.simulation.village.NaturalVergeTest
if ($LASTEXITCODE) { throw 'Apron boundary test failed.' }
$runtime = (@($tests,$output) + $deps + @("$mc/versions/1.20.1/1.20.1.jar") | Select-Object -Unique) -join ';'
$template = Join-Path $root '../../src/main/resources/data/simulation/structures/plot_village.nbt'
& node "$root/verify-gate.mjs" $template core
if ($LASTEXITCODE) { throw 'Core gate verification failed.' }
& node "$root/verify-gate.mjs" "$root/release/plot_village.nbt"
if ($LASTEXITCODE) { throw 'Extended gate verification failed.' }
& $java -Xverify:all -cp $runtime com.eternity.simulation.village.VergeBandTest
if ($LASTEXITCODE) { throw 'Band test failed.' }
& $java -Xverify:all -cp $runtime com.eternity.simulation.village.VergeContourTest
if ($LASTEXITCODE) { throw 'Band test failed.' }
& $java -Xverify:all -cp $runtime com.eternity.simulation.village.VergeSlotTest
if ($LASTEXITCODE) { throw 'Slot verification failed.' }
& node "$root/verify-mine.mjs" "$root/release/plot_village.nbt"
if ($LASTEXITCODE) { throw 'Mine structure verification failed.' }
& $java -Xverify:all -cp $runtime VerifyPlotJar $output $template
if ($LASTEXITCODE) { throw 'Copper Ford verifier failed.' }
& $java -Xverify:all -cp $runtime com.eternity.simulation.village.VergeReliefTest
if ($LASTEXITCODE) { throw 'Relief test failed.' }
& $java -Xverify:all -cp $runtime com.eternity.simulation.village.VergeShelfTest
if ($LASTEXITCODE) { throw 'Shelf test failed.' }
& $java -Xverify:all -cp $runtime com.eternity.simulation.village.VergeSpringsTest
if ($LASTEXITCODE) { throw 'Spring test failed.' }
& $java -Xverify:all -cp $runtime com.eternity.simulation.village.ReplayStateTest
if ($LASTEXITCODE) { throw 'Replay state test failed.' }
& node "$root/verify-routes.mjs" $template
if ($LASTEXITCODE) { throw 'Route verification failed.' }
Write-Output "ARTIFACT=$output"
