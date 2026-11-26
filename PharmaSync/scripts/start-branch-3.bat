@echo off
echo Starting PharmaSync Branch 3 (BR-03) on http://localhost:8083 ...
cd /d "%~dp0.."
mvn -pl branch-app spring-boot:run -Dspring-boot.run.profiles=branch3
