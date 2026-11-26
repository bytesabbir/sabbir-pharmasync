@echo off
echo Starting PharmaSync Head Office on http://localhost:8080 ...
cd /d "%~dp0.."
mvn -pl head-office-app spring-boot:run
