@echo off
echo Starting PharmaSync Branch 2 (BR-02) on http://localhost:8082 ...
cd /d "%~dp0.."
mvn -pl branch-app spring-boot:run -Dspring-boot.run.profiles=branch2
