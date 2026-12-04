@echo off
rem Arranca BancaLab sin Docker: nucleo bancario (8081) + API Gateway con la web (8080).
rem Requisitos: Java 21 o superior y Node.js. La primera vez tarda unos minutos.

cd /d "%~dp0"

if not exist "frontend\dist\index.html" (
  echo Compilando la web...
  pushd frontend
  call npm install --no-audit --no-fund
  call npm run build
  popd
)

start "BancaLab - Nucleo bancario (no cerrar)" cmd /k "cd /d "%~dp0core-bancario" && mvnw.cmd spring-boot:run"
start "BancaLab - API Gateway (no cerrar)" cmd /k "cd /d "%~dp0api-gateway" && mvnw.cmd spring-boot:run"

echo Esperando a que arranquen los servicios...
timeout /t 40 /nobreak >nul
start "" http://localhost:8080
