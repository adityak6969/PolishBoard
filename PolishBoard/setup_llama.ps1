# Run this script in PowerShell on Windows 11 from the PolishBoard project root
# before opening or building in Android Studio.
$ErrorActionPreference = "Stop"

$targetDir = "app/src/main/cpp/llama.cpp"
if (Test-Path $targetDir) {
    Write-Host "llama.cpp already exists at $targetDir. Pulling latest..."
    Push-Location $targetDir
    git pull
    Pop-Location
} else {
    Write-Host "Cloning llama.cpp into $targetDir..."
    git clone --depth 1 https://github.com/ggml-org/llama.cpp.git $targetDir
}
Write-Host "Done. You can now open PolishBoard in Android Studio and sync Gradle."
