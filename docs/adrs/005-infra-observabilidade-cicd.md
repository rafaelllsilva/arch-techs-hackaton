# ADR-005: Infraestrutura Local, Observabilidade, CI/CD e Interface Web

- **Status:** Aceito
- **Contexto:** O desafio exige execução reproduzível, monitoramento, testes automatizados, versionamento no GitHub e pipeline de CI/CD, além de uma demonstração fluida em vídeo de até 10 minutos.
- **Decisão:**
  - **Orquestração local:** `docker-compose.yml` com `fiapx-web` (Nginx), `orchestrator-api`, `video-worker`, `postgres`, `localstack` (versão fixada `3.8`), `mailpit`, `prometheus` e `grafana`.
  - **Provisionamento automatizado:** migrations Flyway versionadas no `orchestrator-api` e Terraform em container (`infra/terraform`) criando o bucket S3, as filas SQS e a `RedrivePolicy` da DLQ no LocalStack. O comando `make up` aguarda os serviços e aplica a configuração com estado local não versionado.
  - **Observabilidade:** métricas expostas via Spring Boot Actuator / Micrometer e coletadas pelo Prometheus + Grafana.
  - **CI/CD no GitHub Actions:** executar `mvn verify` (testes unitários e de integração) nos dois serviços Java e publicar imagens versionadas no **GitHub Container Registry (GHCR)** após aprovação na branch principal (observando que publicar imagem não equivale a deploy automático em produção).
- **Consequências:**
  - *Positivas:* ambiente reprodutível com um único comando, rastreabilidade de qualidade na CI e facilidade para validar todos os cenários de aceite.
  - *Negativas / Trade-offs:* maior consumo de memória local ao subir a stack completa com observabilidade.
