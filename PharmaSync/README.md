# PharmaSync — Offline-First Inventory and Point of Sale for Pharmacy Chains

A Maven multi-module Java 21 + Spring Boot 3.3.5 project implementing offline-first branch POS terminals (H2 file DB + Transactional Outbox) and a central Head Office system (PostgreSQL + Idempotent Sync + Deterministic Conflict Resolution).

## Project Structure
- `shared-domain`: Enums, DTOs, Composite Pack Hierarchy (`Box -> Strip -> Tablet`), Command envelopes, Prescription & Reorder rules.
- `branch-app`: Offline-first Branch POS (Port 8081 / 8082 / 8083), H2 persistence, FEFO strategy, State pattern, Mock Adapters, Observer pattern, Outbox sync.
- `head-office-app`: Central Dashboard & Sync API (Port 8080), PostgreSQL persistence, Idempotent deduplication, Conflict Resolution strategies, Recalls, Transfers.
- `documentation`: Architecture (Mermaid), API Docs, RTM (FR1–FR10 & QA1–QA5), PostgreSQL DDL, Bangla Student Guide.
- `scripts`: Windows `.bat` runners & PostgreSQL setup script.

## Quick Start (Windows)
1. Setup PostgreSQL:
   `psql -U postgres -f scripts\setup-postgres.sql`
2. Build & run all unit, integration, ArchUnit, and QA tests:
   `scripts\run-all-tests.bat`
3. Start Head Office (Port 8080):
   `scripts\start-head-office.bat`
4. Start Branch 1 (Port 8081):
   `scripts\start-branch-1.bat`

## Demo Credentials
- **Head Office Admin** (`http://localhost:8080`): `admin` / `admin123`
- **Branch 1 Pharmacist** (`http://localhost:8081`): `pharmacist` / `pharma123` or `cashier` / `cashier123`
