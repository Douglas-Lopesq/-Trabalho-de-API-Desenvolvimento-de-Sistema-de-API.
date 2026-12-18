# Sistema de Chamados do IFRN

API REST individual para registrar e acompanhar solicitações de suporte. A aplicação usa Java 21, Spring Boot 4, Spring Data JPA, PostgreSQL e Flyway, em camadas de controller, service, repository e model.

## Executar com Docker

Requer Docker Engine e Docker Compose:

```bash
docker compose up --build
```

Após a inicialização, a API responde em `http://localhost:8080`. O PostgreSQL e a aplicação são iniciados juntos, e as migrations criam o esquema e os dados iniciais. Os dados do banco permanecem no volume `postgres_data`.

Se a porta 8080 já estiver ocupada no computador, use outra porta externa, por exemplo:

```bash
API_PORT=8081 docker compose up --build
```

Nesse caso, a API fica disponível em `http://localhost:8081`.

Se a porta PostgreSQL 5432 também estiver ocupada, configure-a junto com a porta da API:

```bash
API_PORT=8081 DB_PORT=5433 docker compose up --build
```

As credenciais padrão do Compose são apenas para desenvolvimento local. Podem ser alteradas pelas variáveis `POSTGRES_DB`, `POSTGRES_USER` e `POSTGRES_PASSWORD`. A aplicação lê conexão e credenciais por `DB_URL`, `DB_USERNAME` e `DB_PASSWORD`; não há senha fixa no `application.properties`.

Para encerrar:

```bash
docker compose down
```

Para apagar também os dados persistidos, remova o volume explicitamente:

```bash
docker compose down --volumes
```

## Desenvolvimento local

Com Java 21, Maven e PostgreSQL disponíveis, configure `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` e `JWT_SECRET`, depois execute. A chave JWT deve ter pelo menos 32 bytes para o algoritmo HMAC usado pela aplicação; em desenvolvimento, gere uma chave temporária com `export JWT_SECRET="$(openssl rand -base64 32)"`.

```bash
mvn spring-boot:run
```

Os testes podem ser executados com:

```bash
mvn test
```

## Teste do fluxo completo

O script [`test-flow.ps1`](./test-flow.ps1) sobe a API com Docker Compose e valida o fluxo
login → abertura de chamado → técnico assume → interação → encerramento. Ele também verifica
o acesso sem token, esperando HTTP `401` ou `403`.

Execute no PowerShell:

```powershell
.\test-flow.ps1
```

Para usar outra porta ou remover os containers ao final:

```powershell
.\test-flow.ps1 -ApiPort 8081 -DownAfter
```

## Dados iniciais

As migrations inserem os setores COTIC e MANUT, quatro categorias e cinco usuários para facilitar a avaliação:

| ID | Nome | Tipo | Setor |
|---:|---|---|---|
| 1 | Ana Solicitante | SOLICITANTE | — |
| 2 | Bruno Solicitante | SOLICITANTE | — |
| 3 | Carla Tecnica | TECNICO | COTIC |
| 4 | Diego Tecnico | TECNICO | MANUT |
| 5 | Administrador | ADMIN | — |

Use, por exemplo, `solicitanteId: 1`, `tecnicoId: 3` e `categoriaId: 1` para abrir e assumir um chamado. Os IDs continuam utilizados nos corpos das operações, mas o usuário autorizado é confirmado pelo token JWT da requisição.

## Endpoints

A matriz completa de perfis por endpoint está na seção `Regras de acesso`.

## Regras de negócio

- Chamados começam em `ABERTO`, com prioridade `MEDIA` por padrão e data de abertura definida pelo sistema.
- Transições permitidas: `ABERTO` → `EM_ATENDIMENTO` → `RESOLVIDO`, ou `ABERTO` → `CANCELADO`.
- Apenas solicitantes abrem chamados; apenas um técnico do setor da categoria pode assumir o chamado.
- Apenas o técnico atribuído pode resolvê-lo, e a solução é obrigatória. Apenas o solicitante original pode cancelá-lo enquanto estiver aberto.
- Só o solicitante e o técnico atribuído podem registrar interações; chamados encerrados não aceitam alterações ou novas interações.
- Categorias com chamados e setores ainda referenciados por categorias ou técnicos não podem ser excluídos.
- Violações de regras retornam `409`; dados inválidos retornam `400`; recursos ausentes retornam `404`. Erros usam JSON com `timestamp`, `status`, `mensagem` e `caminho`.

## Persistência e migrations

O esquema é criado exclusivamente por migrations Flyway em `src/main/resources/db/migration`; o Hibernate usa `ddl-auto=validate` para conferir o mapeamento, sem criar ou alterar tabelas.

O Flyway registra migrations aplicadas em `flyway_schema_history` e valida seus checksums ao iniciar. Alterar uma migration já executada modifica seu checksum e interrompe a validação, evitando que ambientes com históricos diferentes prossigam silenciosamente. Para corrigir o esquema, crie uma nova migration sequencial (`V3__...sql`) em vez de reescrever uma aplicada.

`ddl-auto=update` não é usado em produção porque delega alterações de esquema ao ORM, sem um histórico explícito, reproduzível e revisável, além de dificultar a evolução segura entre ambientes.

## Autenticação da versão 2

O banco inicial contém um administrador:

- Email: `admin@ifrn.edu.br`
- Senha: `Admin@123`

Os solicitantes podem usar:

- `POST /auth/registrar` para criar uma conta com perfil SOLICITANTE.
- `POST /auth/login` com email e senha para receber um token JWT.

Envie o token em todas as demais requisições:

```text
Authorization: Bearer <token>
```

A chave JWT e o tempo de expiração podem ser definidos pelas variáveis `JWT_SECRET` e `JWT_EXPIRATION_MS`.

## Perfis e autorização

- `ADMIN`: administra setores, categorias e usuários/técnicos e lista todos os chamados.
- `SOLICITANTE`: abre chamados próprios, consulta seus chamados e registra interações próprias.
- `TECNICO`: lista chamados do próprio setor, assume chamados, registra interações e resolve chamados atribuídos.

Endpoints sem token retornam `401`. Usuários autenticados sem permissão recebem `403`.

## Exemplos

Veja [`requests.http`](./requests.http) para uma coleção executável com os principais fluxos da API.

## OpenAPI e Swagger

A especificação [`openapi.yaml`](./openapi.yaml) contém a coleção completa de endpoints, schemas,
exemplos de requisição e autenticação JWT. Importe o arquivo no
[Swagger Editor](https://editor.swagger.io/) ou configure-o em uma instância do Swagger UI.

No Swagger UI, execute primeiro `POST /auth/login`, copie o campo `token`, clique em
`Authorize` e informe somente o token. Depois disso, os endpoints protegidos podem ser
executados pelo botão `Try it out`.

## Regras de acesso

A matriz completa de perfis por endpoint está na seção `Regras de acesso`.
