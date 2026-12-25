# FIAP X — ArchTechs

Infraestrutura local e base da `video-api` (Java 21 e Spring Boot). A API expõe saúde e métricas. Autenticação, upload, processamento, publicação de eventos e interface web ainda não estão implementados.

## API de Vídeos

```sh
make api   # compila a imagem, inicia PostgreSQL e API e aguarda a saúde
curl http://localhost:8080/actuator/health
```

Sem Make: `docker compose up --build -d --wait video-api`. A porta publicada é configurável por `API_PORT`. Para iniciar no computador em vez do container, suba apenas `docker compose up -d --wait postgres`, entre em `video-api` e rode `./mvnw spring-boot:run` com JDK 21. Se alterou os padrões do `.env`, exporte as variáveis `POSTGRES_*` no terminal ou IDE. Não execute as duas instâncias na mesma porta.

Para testar, com Docker ativo e JDK 21, execute `./mvnw clean verify` dentro de `video-api` (`mvnw.cmd clean verify` no Windows). O Testcontainers cria um PostgreSQL descartável; os testes não dependem do banco local nem do LocalStack. O workflow do GitHub Actions também valida o Compose e constrói a imagem.

### Linguagem do domínio

Em `br.com.fiap.fiapx`, o pacote `video` contém o modelo e a persistência atuais. Os pacotes `usuario` e `notificacao` documentam os limites das próximas entregas, sem implementar autenticação ou envio de mensagens. O `video-worker` coordena as etapas de processamento de mídia e não acessa o banco da API.

Organize por contexto, com nomes em português brasileiro no código próprio. No contexto `video`, `dominio` contém `Video` e `EstadoVideo` sem Spring ou JPA, `aplicacao` define a porta `RepositorioDeVideos` e `infraestrutura` adapta a persistência. O estado inicial é `PENDENTE`. A chave do original usa o identificador do vídeo, não o nome do arquivo. A consulta exige o identificador do proprietário; a futura autenticação deverá fornecê-lo.

O Flyway cria `users`, `videos`, `outbox_events` e `processed_events` conforme a [arquitetura](docs/arquitetura.md). As tabelas de eventos ainda não publicam nem consomem mensagens. Preserve os nomes dos contratos entre serviços e adicione novas migrations sem alterar as já aplicadas.

## Infraestrutura completa sem a API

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

**PostgreSQL:** banco e usuário `fiapx`, senha `fiapx-local`. O volume `pgdata` preserva o banco após `make down`. As variáveis de inicialização do Postgres só se aplicam a um volume vazio. As migrations em `video-api/src/main/resources/db/migration` são aplicadas ao iniciar a API; o Hibernate valida o mapeamento.

**LocalStack:** região `us-east-1`, chave e segredo `test`. Configure o endpoint da tabela no SDK e use acesso por caminho (path-style) no S3. O Terraform em `infra/terraform` cria o bucket `fiapx-videos` e as filas:

- `video-process-request`: pedidos de processamento. Após três recebimentos sem confirmação, a próxima tentativa de entrega move a mensagem para `video-process-request-dlq`.
- `video-process-request-dlq`: pedidos para reconciliação.
- `video-process-result`: início e resultado do processamento.

As URLs SQS retornadas usam o nome interno `localstack`. Ao desenvolver fora do Compose, configure o SDK para usar o endpoint do host e substitua a origem da URL da fila por `http://localhost:4566` se o cliente usar a URL diretamente.

Use `make plan` para iniciar os serviços e prever alterações sem aplicá-las. O estado (`terraform.tfstate`) e o cache (`.terraform/`) ficam em `infra/terraform` e são ignorados pelo Git. Versione `.terraform.lock.hcl` para manter a versão e os checksums do provider.

O conteúdo do LocalStack é temporário. Após reiniciá-lo, execute `make up` novamente: o Terraform consulta o estado real e recria os recursos ausentes, mas não recupera mensagens nem arquivos. O PostgreSQL pode conservar registros sem arquivos correspondentes. Para simular indisponibilidade do worker, pare apenas o worker, não o LocalStack.

## Observabilidade opcional

Use `make observability` ou `docker compose --profile observability up -d --wait`. O [Grafana](http://localhost:3000) (`admin` / `fiapx-local`) já aponta para o [Prometheus](http://localhost:9090). O perfil inclui a API de vídeos. Em Explore, consulte `up{job="video-api"}`: o valor `1` indica que o Prometheus coletou `/actuator/prometheus` com sucesso.

## Operação

- `make logs`: acompanha os logs de todos os serviços.
- `make down`: remove os containers, inclusive os opcionais, sem apagar o volume do banco.
- `docker compose --profile observability down -v`: reinicia do zero na próxima subida. **Apaga também os dados locais do PostgreSQL.**
