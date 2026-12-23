# C4 Model: Diagrama de Componentes

Visão macro da arquitetura do projeto da Fase 5 (Hackaton) — Sistema de Processamento de Vídeos (FIAP X).

## Diagrama

```mermaid
flowchart TB
  classDef externo    fill:#E9ECF1,stroke:#5A6577,stroke-width:1.5px,color:#131A24
  classDef borda      fill:#FBF1E4,stroke:#A4611F,stroke-width:1.5px,color:#131A24
  classDef rede       fill:#E3F1EF,stroke:#1B6E68,stroke-width:1.5px,color:#131A24
  classDef app        fill:#E9EFF9,stroke:#2B5FA8,stroke-width:1.5px,color:#131A24
  classDef dados      fill:#F0EAF6,stroke:#6A4A85,stroke-width:1.5px,color:#131A24

  pessoa["<b>Usuário</b><br/><i>[Pessoa]</i><br/>Envia vídeos e acompanha o processamento"]
  actions["<b>GitHub Actions</b><br/><i>[Sistema externo · CI/CD]</i><br/>Executa os testes e publica as imagens"]
  ghcr["<b>GitHub Container Registry</b><br/><i>[GHCR]</i><br/>Armazena as imagens versionadas dos serviços"]

  subgraph compose["DOCKER COMPOSE - execução local"]
    direction TB

    web["<b>fiapx-web</b><br/><i>[Nginx]</i><br/>Interface web e proxy reverso para a API"]
    api["<b>orchestrator-api</b><br/><i>[Java · Spring Boot]</i><br/>Autenticação, uploads, outbox, resultados, DLQ e notificações"]
    worker["<b>video-worker</b><br/><i>[Java · Spring Boot + FFmpeg]</i><br/>Extrai frames dos vídeos e gera o ZIP"]
    pg[("<b>PostgreSQL</b><br/><i>[Banco relacional]</i><br/>Usuários, vídeos, outbox e eventos processados")]
    mailpit["<b>Mailpit</b><br/><i>[Servidor SMTP local]</i><br/>Recebe os e-mails de erro"]
    obs["<b>Prometheus + Grafana</b><br/><i>[Observabilidade]</i><br/>Coleta e exibe métricas dos serviços"]

    subgraph ls["LocalStack 3.8"]
      direction TB

      sqs["<b>Amazon SQS</b><br/><i>[request · result · request-dlq]</i><br/>Filas de solicitações, resultados e falhas"]
      s3[("<b>Amazon S3</b><br/><i>[Bucket fiapx-videos]</i><br/>Vídeos originais e arquivos ZIP")]
    end
  end

  pessoa  -->|"<i>Usa</i>"| web
  web     -->|"<i>Proxy reverso de /api/*</i><br/>[HTTP - JSON · JWT]"| api
  api     -->|"<i>Grava usuários, vídeos e outbox</i><br/>[JDBC :5432]"| pg
  api     -->|"<i>Envia original e lê ZIP</i><br/>[S3 API]"| s3
  api     -->|"<i>Publica solicitações e consome resultados e DLQ</i><br/>[SQS API]"| sqs
  api     -.->|"<i>Envia e-mail de erro</i><br/>[SMTP]"| mailpit
  sqs     -->|"<i>Entrega trabalho</i><br/>[SQS API]"| worker
  worker  -->|"<i>Publica início e resultado</i><br/>[SQS API]"| sqs
  worker  -->|"<i>Lê original e envia ZIP</i><br/>[S3 API]"| s3
  obs     -.->|"<i>Coleta métricas</i><br/>[Actuator / Micrometer]"| api
  obs     -.->|"<i>Coleta métricas</i><br/>[Actuator / Micrometer]"| worker
  actions -.->|"<i>Publica imagens versionadas</i><br/>[docker push]"| ghcr

  class pessoa,actions,ghcr,mailpit externo
  class web borda
  class sqs rede
  class api,worker,obs app
  class pg,s3 dados
```
