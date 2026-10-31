# Copyright (c) 2026 Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
# Uso: ./build.ps1 [build|test|clean]   (solo JDK, nessuna dipendenza)
param([ValidateSet('build', 'test', 'clean')][string]$Task = 'build')
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$lint = '-Xlint:all'
function Run($exe) { & $exe @args; if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE } }
# elenco sorgenti in un file argomenti di javac (percorsi con / e tra virgolette)
function SourceList($dir, $out) {
    Get-ChildItem $dir -Recurse -Filter *.java | ForEach-Object { '"' + $_.FullName.Replace('\', '/') + '"' } |
        Set-Content $out -Encoding ascii
}
if ($Task -eq 'clean') { Remove-Item -Recurse -Force out -ErrorAction SilentlyContinue; exit 0 }
Remove-Item -Recurse -Force out -ErrorAction SilentlyContinue
New-Item -ItemType Directory out/main, out/test | Out-Null
SourceList src/main/java out/main.txt
Run javac $lint -Werror --release 25 -d out/main '@out/main.txt'
Set-Content out/manifest.txt 'Main-Class: vaglio.Main' -Encoding ascii
Run jar --create --file out/vaglio.jar --manifest out/manifest.txt -C out/main .
if ($Task -eq 'test') {
    SourceList src/test/java out/test.txt
    Run javac $lint -Werror --release 25 -cp out/main -d out/test '@out/test.txt'
    Run java -cp ("out/main" + [IO.Path]::PathSeparator + "out/test") vaglio.TestMain
}
