@echo off
setlocal

where mvn >nul 2>nul
if errorlevel 1 (
  echo Maven (mvn) is not installed or not on PATH. Install Maven and retry.
  exit /b 1
)

set POM=%~dp0os project\pom.xml
if not exist "%POM%" (
  echo Cannot find pom.xml at: %POM%
  exit /b 1
)

echo Running OS Simulation (JavaFX) via Maven...
mvn -f "%POM%" javafx:run

endlocal
