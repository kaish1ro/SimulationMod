param(
    [string]$MinecraftDirectory = (Join-Path $env:APPDATA '.minecraft')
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
$classpath=(@($srg)+$forge+$paths|Select-Object -Unique) -join ';'
$dir=Join-Path $root "build/$([guid]::NewGuid().ToString('N'))"
$classes="$dir/classes"
New-Item -ItemType Directory -Force $classes,"$root/release"|Out-Null
$files='Selection','Costume','ElderRenderer','CopperElder','Quest','Journal','Story','Motion','Pace','Subtitles','Elder','Dialogue'|ForEach-Object {"$root/$_.java"}
& javac -proc:none --release 17 -encoding UTF-8 -cp $classpath -d $classes $files
if($LASTEXITCODE){throw 'Elder compilation failed'}
$tests=Get-ChildItem "$root/*Test.java"
& javac -proc:none --release 17 -encoding UTF-8 -cp "$classes;$classpath" -d $dir "$root/Weave.java" $tests.FullName
if($LASTEXITCODE){throw 'Test compilation failed'}
& java -cp $dir Weave "$classes/assets/copperelder/textures/entity/weave.png"
if($LASTEXITCODE){throw 'Texture failed'}
$out="$dir/copperelder-0.1.0.jar"
& jar --create --file $out -C $classes . -C "$root/resources" .
if($LASTEXITCODE){throw 'Package failed'}
Push-Location $dir
try {
    foreach($test in $tests){
        & java -cp "$dir;$out;$classpath" "copperelder.$($test.BaseName)"
        if($LASTEXITCODE){throw $test.BaseName}
    }
} finally { Pop-Location }
Copy-Item $out "$root/release" -Force
(Get-FileHash $out).Hash
