-- CheeseChain: registro di audit append-only su PostgreSQL (FR-S6, NFR-S3).
--
-- Va eseguito una volta sul database cheesechain_db, dopo il primo avvio dell'applicazione
-- (Hibernate deve aver già creato la tabella audit_logs):
--
--   psql -U postgres -d cheesechain_db -f docs/postgres-audit-trigger.sql
--
-- Non è uno schema.sql: i test usano H2 e non lo eseguono. Lo script si può rilanciare senza errori.
-- Limite: il proprietario della tabella o un superutente possono rimuovere il trigger.

CREATE OR REPLACE FUNCTION blocca_modifica_audit_logs() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'audit_logs è append-only: operazione % non consentita', TG_OP;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_audit_logs_append_only ON audit_logs;
CREATE TRIGGER trg_audit_logs_append_only
    BEFORE UPDATE OR DELETE ON audit_logs
    FOR EACH ROW EXECUTE FUNCTION blocca_modifica_audit_logs();

-- TRUNCATE non attiva i trigger di riga: serve un trigger a livello di istruzione.
DROP TRIGGER IF EXISTS trg_audit_logs_no_truncate ON audit_logs;
CREATE TRIGGER trg_audit_logs_no_truncate
    BEFORE TRUNCATE ON audit_logs
    FOR EACH STATEMENT EXECUTE FUNCTION blocca_modifica_audit_logs();
