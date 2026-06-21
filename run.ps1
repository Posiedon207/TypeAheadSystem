# PowerShell script to run Spring Boot backend with a portable Maven binary
$MavenVersion = "3.9.6"
$MavenDir = "$PSScriptRoot\.maven"
$MavenZip = "$PSScriptRoot\maven.zip"
$MavenBin = "$MavenDir\apache-maven-$MavenVersion\bin"

if (!(Test-Path "$MavenBin\mvn.cmd")) {
    Write-Host ">>> Local Maven not found. Downloading Maven $MavenVersion..." -ForegroundColor Cyan
    $Url = "https://archive.apache.org/dist/maven/maven-3/$MavenVersion/binaries/apache-maven-$MavenVersion-bin.zip"
    
    # Download zip file
    Invoke-WebRequest -Uri $Url -OutFile $MavenZip
    
    Write-Host ">>> Extracting Maven zip to $MavenDir..." -ForegroundColor Cyan
    if (!(Test-Path $MavenDir)) {
        New-Item -ItemType Directory -Path $MavenDir | Out-Null
    }
    Expand-Archive -Path $MavenZip -DestinationPath $MavenDir -Force
    Remove-Item $MavenZip
}

# Add local maven bin to temporary session path
$env:PATH = "$MavenBin;" + $env:PATH
Write-Host ">>> Portable Maven ready: $(mvn -v)" -ForegroundColor Green

# Go to backend and run spring-boot
cd "$PSScriptRoot\backend"
Write-Host ">>> Compiling and starting Spring Boot Application..." -ForegroundColor Yellow
mvn spring-boot:run
