# ADR-002: Mensageria Assíncrona com Amazon SQS via LocalStack

- **Status:** Aceito
- **Contexto:** O sistema precisa processar vários vídeos simultaneamente, não perder requisições em picos, distinguir `PENDENTE` de `PROCESSANDO` sem que o worker acesse o banco e tratar falhas temporárias/definitivas com segurança.
- **Decisão:** Utilizar **SQS via LocalStack** (unificando S3 e SQS no mesmo container local) com três filas:
  - `video-process-request` (`video-api` → `video-worker`)
  - `video-process-result` (`video-worker` → `video-api`, transportando `PROCESSANDO`, `CONCLUIDO` e `ERRO` com `eventId`)
  - `video-process-request-dlq` (com *RedrivePolicy* para tentativas esgotadas)
  Regras adotadas:
  - O worker só confirma (ACK) a mensagem de requisição após o SQS confirmar a publicação do resultado.
  - Renovação de *visibility timeout* durante processamentos longos.
  - Deduplicação por `eventId` e validação de transição de estado na API de vídeos (`PROCESSANDO` atrasado não reabre `CONCLUIDO` ou `ERRO`).
  - Reconciliação da DLQ verificando existência de ZIP válido no S3 antes de decretar `ERRO`.
- **Consequências:**
  - *Positivas:* elimina um broker separado (como RabbitMQ), unifica SDK AWS no Java, garante resiliência e visibilidade clara de estados.
  - *Negativas / Trade-offs:* exige consistência eventual e controle explícito de idempotência no consumidor.
- **Alternativas descartadas:**
  - *Apache Kafka:* complexidade e consumo de memória elevados para filas de trabalho em ambiente local.
  - *RabbitMQ separado:* exigiria manter um container adicional quando o LocalStack já está presente para o S3.
