# FIAP X — ArchTechs

Infraestrutura local do hackathon de processamento de vídeos. Esta etapa não inclui a API, o worker nem a interface web.

## Início rápido

Na raiz do repositório, com Docker, Compose v2.20+ e Make:

```sh
make up
make check
```

O Compose inicia PostgreSQL, LocalStack e Mailpit. Depois dos health checks, `make up` executa `terraform init` e `terraform apply` em containers temporários. Não precisa de conta AWS, Terraform, AWS CLI ou Python no host. A primeira execução requer internet para baixar imagens e o provider AWS.

Sem Make, execute a sequência equivalente (`docker compose up` sozinho não cria o bucket e as filas):

```sh
docker compose up -d --wait
docker compose run --rm --no-deps terraform init
docker compose run --rm --no-deps terraform apply -auto-approve
sh infra/check.sh
```

O `.env` é opcional: copie `.env.example` para `.env` antes de iniciar se precisar alterar portas ou credenciais. Os valores padrão são exclusivos para desenvolvimento e as portas são publicadas apenas na máquina local.

| Serviço | Acesso pelo host | Endereço na rede Compose |
|---|---|---|
| PostgreSQL | `localhost:15432` | `postgres:5432` |
| LocalStack (S3 e SQS) | `http://localhost:4566` | `http://localstack:4566` |
| SMTP de teste | `localhost:1025` | `mailpit:1025` |
| Caixa de entrada | [Mailpit](http://localhost:8025) | `mailpit:8025` |

**PostgreSQL:** banco e usuário `fiapx`, senha `fiapx-local`. O volume `pgdata` preserva o banco após `make down`. As variáveis de inicialização do Postgres só se aplicam a um volume vazio. As migrations de domínio ficarão na API.

**LocalStack:** região `us-east-1`, chave e segredo `test`. Configure o endpoint da tabela no SDK e use acesso por caminho (path-style) no S3. O Terraform em `infra/terraform` cria o bucket `fiapx-videos` e as filas:

- `video-process-request`: pedidos de processamento. Após três recebimentos sem confirmação, a próxima tentativa de entrega move a mensagem para `video-process-request-dlq`.
- `video-process-request-dlq`: pedidos para reconciliação.
- `video-process-result`: início e resultado do processamento.

As URLs SQS retornadas usam o nome interno `localstack`. Ao desenvolver fora do Compose, configure o SDK para usar o endpoint do host e substitua a origem da URL da fila por `http://localhost:4566` se o cliente usar a URL diretamente.

Use `make plan` para iniciar os serviços e prever alterações sem aplicá-las. O estado (`terraform.tfstate`) e o cache (`.terraform/`) ficam em `infra/terraform` e são ignorados pelo Git. Versione `.terraform.lock.hcl` para manter a versão e os checksums do provider.

O conteúdo do LocalStack é temporário. Após reiniciá-lo, execute `make up` novamente: o Terraform consulta o estado real e recria os recursos ausentes, mas não recupera mensagens nem arquivos. O PostgreSQL pode conservar registros sem arquivos correspondentes. Para simular indisponibilidade do worker, pare apenas o worker, não o LocalStack.

## Observabilidade opcional

Use `make observability` ou `docker compose --profile observability up -d --wait`. O [Grafana](http://localhost:3000) (`admin` / `fiapx-local`) já aponta para o [Prometheus](http://localhost:9090). Em Explore, consulte `up` para verificar a coleta do próprio Prometheus. Adicione os alvos `/actuator/prometheus` em `infra/prometheus/prometheus.yml` quando os serviços Java estiverem disponíveis.

## Operação

- `make logs`: acompanha os logs de todos os serviços.
- `make down`: remove os containers, inclusive os opcionais, sem apagar o volume do banco.
- `docker compose --profile observability down -v`: reinicia do zero na próxima subida. **Apaga também os dados locais do PostgreSQL.**
