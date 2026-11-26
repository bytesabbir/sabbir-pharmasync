@echo off
echo Building all modules and running Unit, Integration, ArchUnit, and QA tests...
cd /d "%~dp0.."
mvn clean test
