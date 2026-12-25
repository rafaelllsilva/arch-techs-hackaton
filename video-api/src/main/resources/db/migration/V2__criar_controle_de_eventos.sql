CREATE TABLE outbox_events (
    id UUID PRIMARY KEY,
    video_id UUID NOT NULL REFERENCES videos(id),
    tipo TEXT NOT NULL,
    conteudo JSONB NOT NULL,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT now(),
    publicado_em TIMESTAMPTZ,
    tentativas INTEGER NOT NULL DEFAULT 0 CHECK (tentativas >= 0)
);
CREATE INDEX eventos_pendentes ON outbox_events (criado_em, id) WHERE publicado_em IS NULL;

CREATE TABLE processed_events (
    evento_id UUID PRIMARY KEY,
    video_id UUID NOT NULL REFERENCES videos(id),
    processado_em TIMESTAMPTZ NOT NULL DEFAULT now()
);
