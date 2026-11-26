-- Run as postgres superuser: psql -U postgres -f scripts\setup-postgres.sql
CREATE USER pharmasync WITH PASSWORD 'pharmasync123';
CREATE DATABASE pharmasync_ho OWNER pharmasync;
GRANT ALL PRIVILEGES ON DATABASE pharmasync_ho TO pharmasync;
