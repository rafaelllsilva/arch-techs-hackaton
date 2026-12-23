# ADR-003: PostgreSQL Único com Acesso Exclusivo do Orquestrador e Transactional Outbox

- **Status:** Aceito
- **Contexto:** É necessário persistir usuários, vídeos, status e eventos com baixo acoplamento entre os microsserviços, sem o peso de subir múltiplos bancos localmente e evitando que vídeos fiquem `PENDENTE` órfãos se a publicação no SQS falhar.
- **Decisão:**
  - Manter uma única instância local de **PostgreSQL**, acessada **exclusivamente pelo `orchestrator-api`** (o `video-worker` permanece *stateless* em relação ao banco).
  - Adotar o padrão **Transactional Outbox** (`outbox_events`) para:
    1. Publicar solicitações no SQS após o commit do vídeo `PENDENTE` no upload (`202 Accepted`).
    2. Disparar notificações de e-mail em caso de `ERRO` confirmado (evitando reprocessar o FFmpeg se o SMTP falhar).
  - Manter tabela `processed_events` para registrar o `eventId` consumido na mesma transação da atualização do vídeo.
  - Considerar chave de idempotência por usuário/solicitação para evitar duplicidade em reenvios.
- **Consequências:**
  - *Positivas:* garante consistência entre banco e fila, elimina acoplamento direto de banco entre serviços e simplifica o ambiente local.
  - *Negativas / Trade-offs:* introduz um job/publicador interno de outbox no orquestrador.
- **Alternativas descartadas:**
  - *Dois bancos PostgreSQL separados:* overhead desnecessário na execução local, pois o worker não possui domínio relacional próprio.
  - *Ambos os serviços acessando as mesmas tabelas:* geraria forte acoplamento de schema.
