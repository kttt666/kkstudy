$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
if (!$env:JAVA_HOME) {throw '请设置 JAVA_HOME 指向 JDK 17'}
$env:Path="$env:JAVA_HOME\bin;$env:Path"
$sdk=$env:ANDROID_HOME
if (!$sdk) {$sdk="$env:LOCALAPPDATA\Android\Sdk"}
$android="$sdk\platforms\android-37\android.jar"
$tools="$sdk\build-tools\36.0.0"
function Invoke-BuildTool {
    param([string]$exe)
    & $exe @args
    if ($LASTEXITCODE -ne 0) {throw "$exe 执行失败"}
}
New-Item -ItemType Directory -Force build,build/classes | Out-Null
if (!(Test-Path build/api.jar)) {
    Invoke-WebRequest https://api.xposed.info/de/robv/android/xposed/api/82/api-82.jar -OutFile build/api.jar
}
if ((Get-FileHash build/api.jar).Hash -ne 'F48C635F1C7469FDEC0E00AD2EA0B7A6B2F5B55065784A35B7CA3A84615E8E25'){throw '接口库校验失败'}
Invoke-BuildTool "$tools\aapt2.exe" compile --dir res -o build/res.zip
Invoke-BuildTool "$tools\aapt2.exe" link -I $android --manifest AndroidManifest.xml -A assets -o build/raw.apk build/res.zip
# 将网页处理函数编入模块，运行时不下载脚本。
$scriptText = Get-Content -LiteralPath practice.js -Encoding UTF8 -Raw
$escaped = $scriptText.Replace('\','\\').Replace('"','\"').Replace("`r",'').Replace("`n",'\n')
$source = 'package cn.practice.light; final class PageScript { static final String CODE="' + $escaped + '"; }'
[IO.File]::WriteAllText("$PSScriptRoot\build\PageScript.java",$source,[Text.UTF8Encoding]::new($false))
Invoke-BuildTool javac -encoding UTF-8 --release 8 -classpath "$android;build/api.jar" -d build/classes build/PageScript.java (Get-ChildItem *.java).FullName
Invoke-BuildTool jar cf build/code.jar -C build/classes .
Invoke-BuildTool "$tools\d8.bat" --min-api 28 --lib $android --classpath build/api.jar --output build build/code.jar
Invoke-BuildTool jar uf build/raw.apk -C build classes.dex
Invoke-BuildTool "$tools\zipalign.exe" -f 4 build/raw.apk build/aligned.apk
if (!(Test-Path build/local.jks)) {
    Invoke-BuildTool keytool -genkeypair -keystore build/local.jks -alias local -storepass android -keypass android -keyalg RSA -validity 3650 -dname CN=Practice
}
Invoke-BuildTool "$tools\apksigner.bat" sign --ks build/local.jks --ks-pass pass:android --out build/Practice.apk build/aligned.apk
Invoke-BuildTool "$tools\apksigner.bat" verify --verbose build/Practice.apk


