ALTER TABLE usuarios ADD COLUMN senha VARCHAR(100);
ALTER TABLE usuarios ADD COLUMN ativo BOOLEAN NOT NULL DEFAULT TRUE;

UPDATE usuarios
SET senha = '$2b$10$Rmf.gHEkCB2dfGS0jlUmouH7/NuWQzL0h9PTu6QjjLo/aiU2taoRi'
WHERE senha IS NULL;

ALTER TABLE usuarios ALTER COLUMN senha SET NOT NULL;

ALTER TABLE usuarios DROP CONSTRAINT usuarios_tipo_check;
ALTER TABLE usuarios ADD CONSTRAINT ck_usuario_tipo
    CHECK (tipo IN ('ADMIN', 'SOLICITANTE', 'TECNICO'));

ALTER TABLE usuarios DROP CONSTRAINT ck_usuario_setor;
ALTER TABLE usuarios ADD CONSTRAINT ck_usuario_setor CHECK (
    (tipo = 'ADMIN' AND setor_id IS NULL) OR
    (tipo = 'TECNICO' AND setor_id IS NOT NULL) OR
    (tipo = 'SOLICITANTE' AND setor_id IS NULL)
);

INSERT INTO usuarios (id, nome, email, matricula, tipo, setor_id, senha, ativo)
VALUES (5, 'Administrador', 'admin@ifrn.edu.br', 'ADMIN001', 'ADMIN', NULL,
        '$2b$10$Qin6DTJ2.EhamxkRd/Tt0.KvpEOpq3.uIN.lLbtk40emTCoNqSiAe', TRUE);

ALTER TABLE usuarios ALTER COLUMN id RESTART WITH 6;
