param(
    [string]$Csdl = "HomeCareDB",
    [ValidateSet("bo sung", "day du")]
    [string]$Lam = "bo sung",
    [switch]$BienDichLai,
    [switch]$GiuCaCu
)

$ErrorActionPreference = "Continue"

try { [Console]::OutputEncoding = [System.Text.Encoding]::UTF8 } catch { }

$Goc = $PSScriptRoot
$Ra = Join-Path $Goc "build_dulieu"

$Jdk = $null
foreach ($d in @("E:\Android Studio\jbr", "C:\Program Files\Android\Android Studio\jbr",
                 $env:JAVA_HOME)) {
    if ($d -and (Test-Path (Join-Path $d "bin\javac.exe"))) { $Jdk = $d; break }
}
if (-not $Jdk) {
    throw "Khong tim thay JDK co javac. Hay dat JAVA_HOME tro vao mot JDK."
}
$Javac = Join-Path $Jdk "bin\javac.exe"
$Java = Join-Path $Jdk "bin\java.exe"
Write-Host "JDK    : $Jdk"

$CacheG = Join-Path $env:USERPROFILE ".gradle\caches\modules-2\files-2.1"
$Jtds = Get-ChildItem -Path $CacheG -Filter "jtds-*.jar" -Recurse -ErrorAction SilentlyContinue |
        Select-Object -First 1
if (-not $Jtds) {
    throw "Khong tim thay jtds-*.jar trong $CacheG. Hay mo du an trong Android Studio de Gradle tai ve."
}
Write-Host "jtds   : $($Jtds.FullName)"

$Them = New-Object System.Collections.Generic.List[string]
$Them.Add($Jtds.FullName)
foreach ($ten in @("junit-4*.jar", "hamcrest-core-*.jar")) {
    $j = Get-ChildItem -Path $CacheG -Filter $ten -Recurse -ErrorAction SilentlyContinue |
         Select-Object -First 1
    if (-not $j) { throw "Khong tim thay $ten trong $CacheG." }
    Write-Host ("thu vien: " + $j.Name)
    $Them.Add($j.FullName)
}
$CpBien = $Them -join ";"

Write-Host "CSDL   : $Csdl"
Write-Host ""

$Dich = Join-Path $Ra "classes\com\example\appchamsocbenhnhan\DuLieuMau.class"
if ($BienDichLai -or -not (Test-Path $Dich)) {
    Write-Host "== Bien dich =="
    if (Test-Path $Ra) { Remove-Item -Recurse -Force $Ra }
    New-Item -ItemType Directory -Force (Join-Path $Ra "classes") | Out-Null

    $Thumuc = @("app\src\main\java", "app\src\test\java",
                "server\src\main\java", "server\src\test\java")
    $Nguon = New-Object System.Collections.Generic.List[string]
    foreach ($t in $Thumuc) {
        $duong = Join-Path $Goc $t
        if (-not (Test-Path $duong)) { continue }
        foreach ($f in Get-ChildItem -Path $duong -Filter "*.java" -Recurse) {
            $co = Select-String -Path $f.FullName -Pattern "^import android(x)?\." -Quiet
            if (-not $co) { $Nguon.Add($f.FullName) }
        }
    }
    Write-Host "So tep bien dich: $($Nguon.Count)"
    $DsNguon = Join-Path $Ra "nguon.txt"
    Set-Content -Path $DsNguon -Value $Nguon -Encoding ascii

    & $Javac -nowarn -encoding UTF-8 -cp $CpBien `
        -d (Join-Path $Ra "classes") "@$DsNguon"
    if (-not (Test-Path $Dich)) { throw "Bien dich that bai." }
    Write-Host "Bien dich xong."
    Write-Host ""
}

Write-Host "== Nap du lieu ($Lam) =="
$Cp = (Join-Path $Ra "classes") + ";" + $CpBien
$Doi = @()
if ($Lam -eq "bo sung") {
    $Doi = @("--bosung")
    if (-not $GiuCaCu) { $Doi += "--camoi" }
}
& $Java "-Dhomecare.testdb=$Csdl" "-Dfile.encoding=UTF-8" `
    "-Dstdout.encoding=UTF-8" "-Dsun.stdout.encoding=UTF-8" -cp $Cp `
    com.example.appchamsocbenhnhan.DuLieuMau @Doi
if ($LASTEXITCODE -ne 0) {
    Write-Host ""
    Write-Host "!!! Nap du lieu THAT BAI (ma thoat $LASTEXITCODE)."
    exit $LASTEXITCODE
}
