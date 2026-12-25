# Arquitetura — Sistema de Processamento de Vídeos (FIAP X)

## 1. Visão Geral

Esta arquitetura evolui o projeto base do hackathon (um fluxo síncrono/monolítico em Go) para uma solução distribuída em **dois microsserviços em Java (Spring Boot)**, com uma interface web independente (`fiapx-web` servida por **Nginx**), execução **100% local via Docker Compose**, **LocalStack (S3 + SQS)** e **PostgreSQL** com acesso exclusivo da API de vídeos.

Principais garantias arquiteturais:
- **Aceite confiável (`202 Accepted`):** uso do padrão *Transactional Outbox* no PostgreSQL para evitar trabalhos órfãos se a publicação no SQS falhar.
- **Processamento simultâneo e resiliência a picos:** fila SQS desacoplando a ingestão dos workers de mídia (FFmpeg).
- **Visibilidade de estado em tempo real:** aviso explícito de início (`PROCESSANDO`) e resultados finais (`CONCLUIDO` / `ERRO`) com `eventId`, deduplicação e bloqueio de regressão de estado.
- **Tratamento robusto de falhas:** *Visibility Timeout* renovável para vídeos longos, *RedrivePolicy* para DLQ, reconciliação antes de decretar erro e notificação desacoplada por e-mail via Outbox + Mailpit.

## 2. Diagrama de Arquitetura

```mermaid
flowchart TB
    U[Usuário] --> WEB[fiapx-web · Nginx]
    WEB -->|REST com JWT após login| API[video-api]
    API -->|Usuários, vídeos e outbox| DB[(PostgreSQL)]
    API -->|Notificação de erro| MAIL[Mailpit]
    subgraph LS[LocalStack]
        Q[video-process-request]
        S3[(S3 · fiapx-videos)]
        R[video-process-result]
        D[video-process-request-dlq]
        Q -->|Tentativas esgotadas| D
    end
    API -->|Publica solicitações| Q
    Q -->|Entrega trabalho| W[video-worker · FFmpeg]
    API <-->|Envia original e lê ZIP| S3
    W <-->|Lê original e envia ZIP| S3
    W -->|Início e resultado| R
    R --> API
    D -->|Reconcilia falhas| API
```

## 3. Componentes

A `video-api` é a única responsável por gravar o estado oficial do vídeo. O `video-worker` coordena o processamento de cada solicitação, da leitura do original até a entrega do ZIP e a publicação do resultado. A API não comanda cada etapa do FFmpeg e o worker não acessa o banco nem envia e-mails.

A API se organiza por responsabilidade: `usuario` cuida de identidade e acesso, `video` gerencia propriedade e ciclo de vida, e `notificacao` entrega os avisos de falha confirmada. Uma falha de SMTP só deve repetir a entrega do aviso, não a extração de imagens.

| Componente | Responsabilidade |
|---|---|
| `fiapx-web` (Nginx) | Serve HTML/CSS/JS estático e faz proxy reverso de `/api/*` para a `video-api` (removendo o prefixo `/api`). |
| `video-api` (Java) | Autenticação JWT, upload para S3, transação de vídeo + outbox no PostgreSQL, publicador da outbox no SQS, consumo de resultados e reconciliação da DLQ, download do ZIP e envio de e-mail via Mailpit. |
| `video-worker` (Java + FFmpeg) | Consome `video-process-request`, publica `PROCESSANDO`, extrai frames (`fps=1`), gera `.zip`, envia para o S3 e publica `CONCLUIDO` ou `ERRO` em `video-process-result`. Não acessa o PostgreSQL. |
| `PostgreSQL` | Banco único com acesso exclusivo da `video-api` (`users`, `videos`, `outbox_events`, `processed_events`). |
| `LocalStack` (S3 + SQS) | Emulação local de object storage (`fiapx-videos`) e filas (`video-process-request`, `video-process-result`, `video-process-request-dlq`). |
| `Mailpit` | Servidor SMTP local com interface web para inspecionar e-mails de erro na demonstração. |
| `Prometheus + Grafana` | Coleta e visualização de métricas via Spring Boot Actuator / Micrometer. |

## 4. Ciclo de Vida e Transição de Estados

| Estado | Quando registrar | Origem |
|---|---|---|
| `PENDENTE` | Upload aceito e gravado com outbox no banco | `video-api` |
| `PROCESSANDO` | Worker iniciou a extração/empacotamento | `video-worker` (via `video-process-result`) |
| `CONCLUIDO` | ZIP salvo no S3 e confirmado | `video-worker` (via `video-process-result`) |
| `ERRO` | Falha definitiva confirmada ou DLQ reconciliada | `video-worker` ou `video-api` |

**Regras de consistência:**
- A API aceita `CONCLUIDO` ou `ERRO` mesmo se o aviso de `PROCESSANDO` não tiver chegado antes.
- Um evento `PROCESSANDO` atrasado nunca reabre um vídeo em `CONCLUIDO` ou `ERRO`.
- Cada evento consumido grava seu `eventId` em `processed_events` na mesma transação que atualiza `videos`, garantindo idempotência.

## 5. Contratos de Mensagens (SQS)

### `video-process-request` (`video-api` → `video-worker`)
```json
{
  "eventId": "uuid-do-evento",
  "videoId": "uuid-do-video",
  "userId": "uuid-do-usuario",
  "s3InputKey": "uploads/uuid-do-video/original.ext",
  "attempt": 1
}
```
*(Sem `userEmail`: a API de vídeos já conhece o destinatário no banco.)*

### `video-process-result` (`video-worker` → `video-api`)
```json
{
  "eventId": "uuid-do-evento",
  "videoId": "uuid-do-video",
  "status": "PROCESSANDO | CONCLUIDO | ERRO",
  "s3OutputKey": "outputs/uuid-do-video/frames.zip",
  "errorMessage": "Descrição segura do erro (apenas quando ERRO)"
}
```

## 6. Regras de Processamento e Interface

- **Upload (`POST /videos`):** valida formato/tamanho (limites alinhados entre Nginx e API), salva o original no S3 preservando a extensão real (não renomear tudo para `.mp4`), grava `videos` + `outbox_events` na mesma transação e retorna `202 Accepted`. Se o banco falhar, tenta remover o objeto órfão no S3.
- **Processamento FFmpeg:** mantém o comportamento do projeto base extraindo **1 frame PNG por segundo (`fps=1`)**, isolando diretórios temporários por `videoId` e tentativa, com limpeza garantida em sucesso ou erro.
- **Falhas e DLQ:**
  - *Falhas temporárias:* permitir nova entrega na fila sem notificar o usuário; renovar *visibility timeout* enquanto o worker estiver ativo.
  - *Falhas definitivas:* publicar `ERRO` e só confirmar (ACK) a mensagem de requisição após o SQS confirmar a publicação do resultado.
  - *DLQ:* antes de marcar `ERRO`, verificar se já existe `CONCLUIDO` ou ZIP válido no S3; ao confirmar `ERRO`, criar uma única entrada de notificação de e-mail na `outbox_events`.
- **Interface `fiapx-web`:** login (`POST /auth/login`), envio (`POST /videos` multipart `video`), polling (`GET /videos` a cada 5s enquanto houver itens ativos) e download autenticado (`GET /videos/{id}/download` via `fetch` com header `Authorization: Bearer <jwt>`).

## 7. Cenários de Aceite

- [ ] Enviar dois vídeos com o mesmo nome simultaneamente e conferir que os ZIPs contêm as imagens corretas, sem mistura.
- [ ] Pausar os workers, enviar uma sequência de vídeos e retomar o consumo. Conferir cada `videoId` aceito até o estado final.
- [ ] Simular falha apenas na publicação SQS, mantendo o S3 disponível. Restaurar a publicação e verificar que a outbox libera os trabalhos sem novo upload.
- [ ] Repetir um resultado e entregar um aviso de início atrasado. O estado final não deve regredir nem gerar nova solicitação de e-mail.
- [ ] Testar vídeo inválido e, separadamente, esgotar as tentativas de uma falha temporária. Verificar status, tratamento da DLQ e notificação no Mailpit.
- [ ] Entrar com outra conta e confirmar que ela não consegue listar nem baixar o vídeo anterior, inclusive pela URL direta.

## 8. Roteiro Sugerido para o Vídeo (até 10 min)

1. Apresentar a documentação, os ADRs e o diagrama de arquitetura.
2. Pausar o `video-worker` e enviar múltiplos vídeos pela `fiapx-web` para demonstrar o acúmulo na fila SQS.
3. Retomar os workers e mostrar o processamento paralelo e a transição `PENDENTE → PROCESSANDO → CONCLUIDO`.
4. Baixar um ZIP gerado e conferir os frames `fps=1`.
5. Enviar um vídeo inválido e mostrar o status `ERRO` e o e-mail recebido no Mailpit.
