param(
    [Parameter(Mandatory = $true)] [string]$BaseJar,
    [string]$MinecraftDirectory = (Join-Path $env:APPDATA '.minecraft'),
    [switch]$Verify
)

$ErrorActionPreference = 'Stop'
$mc = (Resolve-Path -LiteralPath $MinecraftDirectory).Path
$lib = Join-Path $mc 'libraries'
$source = (Resolve-Path -LiteralPath $BaseJar).Path
if ((Get-FileHash -LiteralPath $source).Hash -ne '0CCA50F5A24DF865C0B230F0B92EBDC75903582044D4BFDE32A21E2D43E12DCB') {
    throw 'Provide the original simulation-0.1.0.jar from the modpack.'
}
$root = $PSScriptRoot
$template = (Resolve-Path -LiteralPath "$root/../../src/main/resources/data/simulation/structures/plot_village.nbt").Path
$build = Join-Path $root "build/$([guid]::NewGuid().ToString('N'))"
$classes = Join-Path $build 'classes'
$paths = foreach ($version in @('1.20.1', '1.20.1-forge-47.4.10')) {
    $json = Get-Content -Raw -LiteralPath "$mc/versions/$version/$version.json" | ConvertFrom-Json
    foreach ($dependency in $json.libraries) {
        if ($dependency.downloads.artifact.path) {
            $file = Join-Path $lib $dependency.downloads.artifact.path
            if (Test-Path -LiteralPath $file) { $file }
        }
    }
}
$srg = (Get-ChildItem "$lib/net/minecraft/client/1.20.1-*/*srg.jar").FullName
$forge = (Get-ChildItem "$lib/net/minecraftforge/forge/1.20.1-47.4.10/*universal.jar").FullName
$asm = @(Get-ChildItem "$lib/org/ow2/asm/*/9.8/*.jar" | ForEach-Object FullName)
$classpath = (@($source, $srg, $forge) + $asm + $paths | Select-Object -Unique) -join ';'
New-Item -Force -ItemType Directory -Path $classes, $build | Out-Null
& javac -proc:none --release 17 -encoding UTF-8 -cp $classpath -d $classes "$root/PlotVillageTerrain.java" "$root/PlotVillageLandscape.java" "$root/PlotVillageSite.java" "$root/PlotVillageCleanup.java" "$root/HarmonicVerge.java" "$root/ReplayMode.java" "$root/VergeSprings.java" "$root/VergeRelief.java" "$root/VergeBand.java"
if ($LASTEXITCODE) { throw 'Terrain compilation failed' }
& javac -proc:none --release 17 -encoding UTF-8 -cp ($asm -join ';') -d $build "$root/PatchPlotManager.java"
if ($LASTEXITCODE) { throw 'Manager patcher compilation failed' }
& java -cp ((@($build) + $asm) -join ';') PatchPlotManager $source $classes
if ($LASTEXITCODE) { throw 'Manager patch failed' }
& node "$root/edge-profile.mjs" $template "$classes/com/eternity/simulation/village/plot-village-edges.txt" "$classes/com/eternity/simulation/village/plot-village-water.txt" "$classes/com/eternity/simulation/village/plot-village-mine.txt" "$classes/com/eternity/simulation/village/plot-village-footprint.txt"
if ($LASTEXITCODE) { throw 'Edge profile extraction failed' }
& javac -proc:none --release 17 -encoding UTF-8 -cp $classpath -d $build "$root/SplitVillageTemplate.java" "$root/ShapeVillageTemplate.java"
if ($LASTEXITCODE) { throw 'Template splitter compilation failed' }
& java -Xmx1g -cp "$build;$classpath" SplitVillageTemplate $template "$classes/data/simulation/structures/plot_village_tiles"
if ($LASTEXITCODE) { throw 'Template split failed' }
$extended = "$classes/data/simulation/structures/plot_village.nbt"
$profiles = "$classes/com/eternity/simulation/village"
Copy-Item -LiteralPath $template -Destination "$classes/data/simulation/structures/plot_village_legacy.nbt"
Copy-Item -LiteralPath $template -Destination "$classes/data/simulation/structures/plot_village_original.nbt"
& java -Xmx2g -cp "$build;$classpath" ShapeVillageTemplate $template $extended "$profiles/plot-village-apron.txt" "$profiles/plot-village-floors.txt" "$profiles/plot-village-surface.txt" "$profiles/plot-village-lowest.txt" "$root/release/plot_village.nbt"
if ($LASTEXITCODE) { throw 'Village shaping failed' }
& java -Xmx1g -cp "$build;$classpath" SplitVillageTemplate $extended "$classes/data/simulation/structures/plot_village_extended_tiles"
if ($LASTEXITCODE) { throw 'Extended template split failed' }
$output = Join-Path $build 'simulation-0.1.0.jar'
Copy-Item -LiteralPath $source -Destination $output
& jar --update --file $output -C $classes .
if ($LASTEXITCODE) { throw 'Jar update failed' }
if ($Verify) {
    & node "$root/verify-gate.mjs" $template core
    if ($LASTEXITCODE) { throw 'Core gate verification failed.' }
    & node "$root/verify-gate.mjs" $extended
    if ($LASTEXITCODE) { throw 'Direct placement verification failed' }
    & javac -proc:none --release 17 -encoding UTF-8 -cp $classes -d $build "$root/VergeSlotTest.java" "$root/VergeBandTest.java" "$root/VergeContourTest.java"
    if ($LASTEXITCODE) { throw 'Slot test compilation failed' }
    & java -cp "$build;$output" com.eternity.simulation.village.VergeBandTest
    if ($LASTEXITCODE) { throw 'Band test failed.' }
    & java -cp "$build;$output" com.eternity.simulation.village.VergeContourTest
    if ($LASTEXITCODE) { throw 'Band test failed.' }
    & java -cp "$build;$output" com.eternity.simulation.village.VergeSlotTest
    if ($LASTEXITCODE) { throw 'Slot test failed' }
    foreach ($file in @($template, $extended)) {
        $tiles = if ($file -eq $extended) { 'plot_village_extended_tiles' } else { 'plot_village_tiles' }
        & node "$root/verify-mine.mjs" $file "$classes/data/simulation/structures/$tiles"
        if ($LASTEXITCODE) { throw 'Mine structure verification failed' }
    }
    & javac -proc:none --release 17 -encoding UTF-8 -cp "$classes;$classpath" -d $build "$root/VerifyPlotJar.java" "$root/HarmonicVergeTest.java" "$root/NaturalVergeTest.java" "$root/ReplayStateTest.java" "$root/VergeSpringsTest.java" "$root/VergeReliefTest.java" "$root/VergeShelfTest.java"
    if ($LASTEXITCODE) { throw 'Verifier compilation failed' }
    foreach ($test in @('HarmonicVergeTest','NaturalVergeTest')) {
        & java -Xverify:all -cp "$build;$output" "com.eternity.simulation.village.$test"
        if ($LASTEXITCODE) { throw "$test failed" }
    }
    $runtimeClasspath = (@($build, $output, $srg, $forge) + $asm + $paths + @("$mc/versions/1.20.1/1.20.1.jar") |
        Select-Object -Unique) -join ';'
    & java -Xverify:all -cp $runtimeClasspath VerifyPlotJar $output $template
    if ($LASTEXITCODE) { throw 'Jar verification failed' }
    & java -Xverify:all -cp $runtimeClasspath com.eternity.simulation.village.VergeReliefTest
    if ($LASTEXITCODE) { throw 'Relief test failed.' }
    & java -Xverify:all -cp $runtimeClasspath com.eternity.simulation.village.VergeShelfTest
    if ($LASTEXITCODE) { throw 'Shelf test failed.' }
    & java -Xverify:all -cp $runtimeClasspath com.eternity.simulation.village.VergeSpringsTest
    if ($LASTEXITCODE) { throw 'Spring test failed.' }
    & java -Xverify:all -cp $runtimeClasspath com.eternity.simulation.village.ReplayStateTest
    if ($LASTEXITCODE) { throw 'Replay state test failed.' }
    & node "$root/verify-routes.mjs" $template
    if ($LASTEXITCODE) { throw 'Route verification failed' }
}
Get-Item -LiteralPath $output | Select-Object FullName,Length
