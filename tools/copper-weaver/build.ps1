param(
    [string]$MinecraftDirectory = (Join-Path $env:APPDATA '.minecraft'),
    [string]$Simulation = "$PSScriptRoot/../copper-ford/release/simulation-0.1.0.jar"
)
$ErrorActionPreference='Stop'
$root=$PSScriptRoot
$lib=Join-Path $MinecraftDirectory 'libraries'
$paths=foreach($version in '1.20.1','1.20.1-forge-47.4.10'){
    $meta=Get-Content -Raw "$MinecraftDirectory/versions/$version/$version.json" | ConvertFrom-Json
    foreach($artifact in $meta.libraries.downloads.artifact.path){
        if($artifact -and (Test-Path "$lib/$artifact")){Join-Path $lib $artifact}
    }
}
$srg=(Get-ChildItem "$lib/net/minecraft/client/1.20.1-*/*srg.jar").FullName
$forge=(Get-ChildItem "$lib/net/minecraftforge/*/1.20.1-47.4.10/*.jar").FullName
$classpath=(@((Resolve-Path $Simulation).Path,$srg)+$forge+$paths|Select-Object -Unique) -join ';'
$build=Join-Path $root "build/$([guid]::NewGuid().ToString('N'))"
$classes=Join-Path $build 'classes'
New-Item -ItemType Directory -Force -Path $classes,"$root/release"|Out-Null
$files='Anatomy','Suspension','Rig','Web','Chamber','Goliath','CopperWeaver','WeaverRenderer','Combat','Fight','Silk','Broodling' | ForEach-Object {"$root/$_.java"}
& javac -proc:none --release 17 -encoding UTF-8 -cp $classpath -d $classes $files
if($LASTEXITCODE){throw 'Weaver compile failed'}
& javac -proc:none --release 17 -encoding UTF-8 -cp $classes -d $build "$root/WeaverTest.java" "$root/BoundsTest.java" "$root/Hide.java" "$root/CombatTest.java" "$root/MotionTest.java" "$root/TacticsTest.java" "$root/RigTest.java" "$root/TransitionsTest.java" "$root/ContactTest.java" "$root/PaceTest.java" "$root/FacingTest.java" "$root/SuspensionTest.java" "$root/DetailTest.java" "$root/ReleaseTest.java" "$root/AnchorTest.java"
if($LASTEXITCODE){throw 'Test compile failed'}
& javac -proc:none --release 17 -encoding UTF-8 -cp "$build;$classes" -d $build "$root/SnareTest.java" "$root/OverlapTest.java"
if($LASTEXITCODE){throw 'Snare test compile failed'}
& java -cp "$build;$classes" copperweaver.OverlapTest
if($LASTEXITCODE){throw 'Overlapping target test failed'}
& java -cp "$build;$classes;$classpath" copperweaver.SnareTest
if($LASTEXITCODE){throw 'Snare test failed'}
& java -cp "$build;$classes" copperweaver.CombatTest
if($LASTEXITCODE){throw 'Combat test failed'}
& java -cp "$build;$classes" copperweaver.RigTest
if($LASTEXITCODE){throw 'Rig test failed'}
& java -cp "$build;$classes" copperweaver.TransitionsTest
if($LASTEXITCODE){throw 'Transition test failed'}
& java -Xmx512m -cp "$build;$classes" copperweaver.PaceTest
if($LASTEXITCODE){throw 'Pace test failed'}
& java -cp "$build;$classes" copperweaver.MotionTest
if($LASTEXITCODE){throw 'Motion test failed'}
& java -cp "$build;$classes" copperweaver.TacticsTest
if($LASTEXITCODE){throw 'Tactics test failed'}
& java -cp "$build;$classes" copperweaver.WeaverTest
if($LASTEXITCODE){throw 'Weaver tests failed'}
& java -cp "$build;$classes;$classpath" copperweaver.FacingTest
if($LASTEXITCODE){throw 'Facing test failed'}
& java -cp "$build;$classes;$classpath" copperweaver.ContactTest
if($LASTEXITCODE){throw 'Contact test failed'}
& java -cp "$build;$classes;$classpath" copperweaver.BoundsTest
if($LASTEXITCODE){throw 'Bounds test failed'}
& java -cp "$build;$classes;$classpath" copperweaver.AnchorTest
if($LASTEXITCODE){throw 'Attachment test failed'}
& java -cp "$build;$classes" copperweaver.ReleaseTest
if($LASTEXITCODE){throw 'Release test failed'}
& java -cp "$build;$classes" copperweaver.SuspensionTest
if($LASTEXITCODE){throw 'Suspension test failed'}
& java -cp $build Hide "$classes/assets/copperweaver/textures/entity/goliath.png" "$classes/assets/copperweaver/textures/item/weaver_fang.png"
if($LASTEXITCODE){throw 'Texture build failed'}
& node "$root/../copper-ford/verify-mine.mjs" "$root/../copper-ford/release/plot_village.nbt"
if($LASTEXITCODE){throw 'Check the arena template'}
& java -cp "$build;$classes;$root/resources" copperweaver.DetailTest
if($LASTEXITCODE){throw 'Texture or loot test failed'}
$output="$root/release/copperweaver-0.4.0.jar"
& jar --create --file $output -C $classes . -C "$root/resources" .
if($LASTEXITCODE){throw 'Weaver JAR failed'}
Get-FileHash $output
