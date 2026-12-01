CREATE TABLE installation_metadata (
    id BIGINT PRIMARY KEY CHECK (id = 1),
    schema_label VARCHAR(80) NOT NULL
);
INSERT INTO installation_metadata (id, schema_label) VALUES (1, 'Fundação — Fase 1');
COMMENT ON TABLE installation_metadata IS 'Registro técnico da instalação; sem dados financeiros.';
