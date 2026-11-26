@echo off
echo Starting PharmaSync Branch 1 (BR-01) on http://localhost:8081 ...
cd /d "%~dp0.."
mvn -pl branch-app spring-boot:run
