CREATE TABLE users (
    id UUID PRIMARY KEY,
    email TEXT NOT NULL CHECK (btrim(email) <> ''),
    senha_hash TEXT NOT NULL CHECK (senha_hash <> ''),
    criado_em TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX usuarios_email_unico ON users (lower(btrim(email)));

CREATE TABLE videos (
    id UUID PRIMARY KEY,
    usuario_id UUID NOT NULL REFERENCES users(id),
    nome_original TEXT NOT NULL CHECK (btrim(nome_original) <> ''),
    chave_original TEXT NOT NULL UNIQUE CHECK (btrim(chave_original) <> ''),
    estado VARCHAR(20) NOT NULL DEFAULT 'PENDENTE'
        CHECK (estado IN ('PENDENTE', 'PROCESSANDO', 'CONCLUIDO', 'ERRO')),
    chave_zip TEXT,
    mensagem_erro TEXT,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT now(),
    versao BIGINT NOT NULL DEFAULT 0,
    CHECK ((estado = 'CONCLUIDO') = (chave_zip IS NOT NULL)),
    CHECK (mensagem_erro IS NULL OR estado = 'ERRO')
);
CREATE INDEX videos_do_usuario ON videos (usuario_id, criado_em DESC, id);
