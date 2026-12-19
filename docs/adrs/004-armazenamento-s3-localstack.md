# ADR-004: Armazenamento de Objetos com S3 via LocalStack

- **Status:** Aceito
- **Contexto:** Os serviços precisam trocar vídeos originais e arquivos `.zip` sem depender de disco compartilhado entre containers, preservando a extensão real do arquivo e isolando diretórios temporários por vídeo/tentativa.
- **Decisão:** Utilizar **S3 via LocalStack** (bucket `fiapx-videos`) encapsulado por uma interface de armazenamento (`VideoStorageService`) no Java.
  - O `orchestrator-api` faz upload do original preservando a extensão e lê o `.zip` no download autenticado.
  - Se a gravação no banco falhar após o upload no S3, a API tenta remover o objeto sem registro e não retorna `202`.
  - O `video-worker` isola arquivos temporários em disco por `videoId` e tentativa, realizando limpeza em sucesso ou erro, e extrai frames em `fps=1`.
  - Na reconciliação da DLQ, o orquestrador verifica se há um ZIP válido no S3 antes de confirmar falha definitiva.
- **Consequências:**
  - *Positivas:* elimina acoplamento de volume compartilhado entre containers e oferece paridade real com a API S3 da AWS.
  - *Negativas / Trade-offs:* exige script de inicialização (`localstack/init-aws.sh`) e versão fixada da imagem do LocalStack.
- **Alternativas descartadas:**
  - *Volume local compartilhado:* limitaria a simulação de réplicas independentes e divergiria de arquiteturas modernas em nuvem.
