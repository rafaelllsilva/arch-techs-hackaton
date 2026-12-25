# ADR-001: Arquitetura em Dois Microsserviços Java e Interface Web Independente

- **Status:** Aceito
- **Contexto:** O projeto base em Go (`projeto-fiapx.zip`) processa o vídeo e gera o `.zip` em um fluxo único e acoplado, dificultando escalabilidade e absorção de picos. A equipe domina o ecossistema **Java (Spring Boot)** e precisa entregar uma solução completa em ambiente local.
- **Decisão:** Adotar uma arquitetura composta por:
  1. `fiapx-web` (Nginx): interface web independente para login, upload assíncrono, acompanhamento por polling e download autenticado.
  2. `video-api` (Java / Spring Boot): autenticação JWT, gestão de usuários/vídeos/outbox, publicação no SQS, consumo de resultados, reconciliação da DLQ, download e notificação de erro.
  3. `video-worker` (Java / Spring Boot + FFmpeg): worker *stateless* focado exclusivamente no processamento de vídeos (`fps=1`) e empacotamento em `.zip`.
- **Limites de responsabilidade:** a `video-api` registra o estado oficial e solicita processamento; o `video-worker` decide como executar as etapas de mídia, trata falhas técnicas e informa início e resultado. A API não coordena chamadas individuais ao FFmpeg.
- **Consequências:**
  - *Positivas:* separa a experiência do usuário da camada de API e isola o processamento pesado de mídia, permitindo escalar workers horizontalmente; mantém stack única em Java.
  - *Negativas / Trade-offs:* requer contratos assíncronos claros e proxy reverso configurado no Nginx.
- **Alternativas descartadas:**
  - *Manter monólito em Go:* não atende aos objetivos de microsserviços e exige curva de aprendizado extra do time.
  - *Fragmentar em 4 ou mais microsserviços:* overhead operacional desnecessário para o escopo do hackathon.
