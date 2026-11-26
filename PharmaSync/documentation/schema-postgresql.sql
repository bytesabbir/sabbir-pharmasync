-- PostgreSQL Schema Reference for PharmaSync Head Office (pharmasync_ho)
-- Note: Hibernate (spring.jpa.hibernate.ddl-auto=update) also creates/updates these tables automatically.

CREATE TABLE IF NOT EXISTS branches (
    branch_id VARCHAR(30) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    region_code VARCHAR(40) NOT NULL,
    device_secret VARCHAR(255) NOT NULL,
    last_sync_at TIMESTAMP WITH TIME ZONE,
    last_ack_sequence BIGINT DEFAULT 0,
    pending_operations_reported BIGINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS central_medicines (
    medicine_id VARCHAR(40) PRIMARY KEY,
    generic_name VARCHAR(255) NOT NULL,
    brand_name VARCHAR(255) NOT NULL,
    strength VARCHAR(100) NOT NULL,
    dosage_form VARCHAR(100) NOT NULL,
    prescription_only BOOLEAN NOT NULL,
    barcode VARCHAR(100) UNIQUE NOT NULL,
    strips_per_box INT NOT NULL DEFAULT 10,
    tablets_per_strip INT NOT NULL DEFAULT 10,
    base_tablet_price NUMERIC(12,2) NOT NULL,
    supplier_lead_time_days INT NOT NULL DEFAULT 5,
    safety_stock_units INT NOT NULL DEFAULT 50,
    catalog_version BIGINT DEFAULT 1,
    updated_at TIMESTAMP WITH TIME ZONE
);

CREATE TABLE IF NOT EXISTS regional_price_lists (
    id BIGSERIAL PRIMARY KEY,
    region_code VARCHAR(40) NOT NULL,
    medicine_id VARCHAR(40) NOT NULL,
    tablet_price NUMERIC(12,2) NOT NULL,
    effective_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_region_med UNIQUE (region_code, medicine_id)
);

CREATE TABLE IF NOT EXISTS central_batches (
    id BIGSERIAL PRIMARY KEY,
    branch_id VARCHAR(30) NOT NULL,
    batch_number VARCHAR(60) NOT NULL,
    medicine_id VARCHAR(40) NOT NULL,
    expiry_date DATE NOT NULL,
    quantity_units INT NOT NULL,
    purchase_price NUMERIC(12,2) NOT NULL,
    selling_price NUMERIC(12,2) NOT NULL,
    status VARCHAR(20) NOT NULL,
    discrepancy_flagged BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uk_ho_branch_batch UNIQUE (branch_id, batch_number)
);

CREATE TABLE IF NOT EXISTS sync_acknowledgements (
    operation_id UUID PRIMARY KEY,
    branch_id VARCHAR(30) NOT NULL,
    operation_type VARCHAR(40) NOT NULL,
    sequence_number BIGINT NOT NULL,
    payload_json TEXT NOT NULL,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    acknowledged_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE IF NOT EXISTS recalls (
    recall_id VARCHAR(50) PRIMARY KEY,
    batch_number VARCHAR(60) NOT NULL,
    medicine_id VARCHAR(40) NOT NULL,
    reason VARCHAR(255) NOT NULL,
    recalled_at TIMESTAMP WITH TIME ZONE NOT NULL,
    issued_by VARCHAR(100) NOT NULL
);

CREATE TABLE IF NOT EXISTS conflict_records (
    conflict_id UUID PRIMARY KEY,
    branch_id VARCHAR(30) NOT NULL,
    conflict_type VARCHAR(30) NOT NULL,
    medicine_id VARCHAR(40),
    batch_number VARCHAR(60),
    reference_receipt VARCHAR(80),
    affected_units INT,
    financial_difference NUMERIC(12,2),
    description VARCHAR(500) NOT NULL,
    resolved BOOLEAN DEFAULT FALSE,
    detected_at TIMESTAMP WITH TIME ZONE NOT NULL
);
