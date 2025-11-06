-- V2__request_log_schema.sql
-- Request log table + defensive creation of indexes that reference other tables.
-- This migration is safe even if other tables (e.g., sessions) are added by later migrations.

CREATE TABLE IF NOT EXISTS request_log (
  id BIGSERIAL PRIMARY KEY,
  ts TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
  method VARCHAR(16) NOT NULL,
  path TEXT NOT NULL,
  status INTEGER,
  duration_ms INTEGER,
  user_id BIGINT,
  correlation_id UUID,
  details JSONB
);

-- Use a DO block to guard index creation when referenced tables do not exist.
DO $$
BEGIN
  -- Create indexes for request_log (table exists above)
  IF NOT EXISTS (SELECT 1 FROM pg_class c WHERE c.relname = 'idx_request_log_ts') THEN
    CREATE INDEX idx_request_log_ts ON request_log (ts);
  END IF;

  IF NOT EXISTS (SELECT 1 FROM pg_class c WHERE c.relname = 'idx_request_log_path') THEN
    CREATE INDEX idx_request_log_path ON request_log (path);
  END IF;

  -- Defensive: create sessions-related indexes only if sessions table exists
  IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema='public' AND table_name='sessions') THEN
    IF NOT EXISTS (SELECT 1 FROM pg_class c WHERE c.relname = 'idx_sessions_token') THEN
      CREATE INDEX idx_sessions_token ON sessions (token);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_class c WHERE c.relname = 'idx_sessions_last_active') THEN
      CREATE INDEX idx_sessions_last_active ON sessions (last_active);
    END IF;
  END IF;

  -- If you later add other indexes referencing other tables, follow the same pattern.
END$$;
