# Roteiro: Docker Compose e fluxo de chamado

Este roteiro sobe a API e o PostgreSQL, autentica um solicitante e um técnico, e demonstra o ciclo **login → abrir chamado → acesso negado → técnico assume → interação → encerramento**. Os exemplos usam `curl` e `jq` no terminal.

## 1. Pré-requisitos

- Docker Engine em execução e Docker Compose v2 (`docker compose`).
- `curl` e `jq` instalados para executar os exemplos e extrair IDs/tokens.
- Portas 8080 (API) e 5432 (PostgreSQL) livres, ou configure portas alternativas antes de subir.

Execute os comandos a partir da raiz do projeto.

## 2. Subir os serviços

```bash
docker compose up --build
```

A primeira execução pode demorar enquanto as imagens e dependências são baixadas. Aguarde o PostgreSQL ficar saudável e a API concluir a inicialização. O Compose só inicia a API depois do healthcheck do banco passar. Quando as mensagens de inicialização estabilizarem, deixe esse terminal aberto e use outro terminal para as requisições.

Para iniciar em segundo plano, use `docker compose up --build -d` e acompanhe a inicialização com:

```bash
docker compose logs -f db api
```

Para executar automaticamente o fluxo demonstrado neste documento, rode na raiz do projeto:

```bash
bash scripts/demo-fluxo-chamado.sh
```

O script sobe os serviços em segundo plano, aguarda a API e executa as verificações de `401`, `403`, login, abertura, assunção, interação e resolução. Os serviços ficam ativos ao final. Se já iniciou o Compose manualmente, use `bash scripts/demo-fluxo-chamado.sh --no-start`. De outro diretório, informe o caminho completo para o script.

A API fica disponível em `http://localhost:8080`. Para parar os serviços, use `docker compose down`. Isso mantém os dados no volume `postgres_data`; use `docker compose down --volumes` somente se também quiser apagar o banco local e reiniciar as migrations/dados iniciais.

## 3. Fazer login como solicitante

O banco inicial contém a solicitante Ana (ID `1`) e a técnica Carla (ID `3`), ambas com senha inicial `Senha@123`. A categoria `1` pertence ao setor COTIC, o mesmo setor da técnica Carla.

No segundo terminal, defina a URL e capture o JWT do solicitante:

```bash
export BASE_URL=http://localhost:8080
export TOKEN_SOLICITANTE=$(curl -sS -X POST "$BASE_URL/auth/login" \
  -H 'Content-Type: application/json' \
  -d '{"email":"ana.solicitante@ifrn.edu.br","senha":"Senha@123"}' \
  | jq -r '.token')
```

Confirme que `TOKEN_SOLICITANTE` não está vazio:

```bash
test -n "$TOKEN_SOLICITANTE" && echo 'Login do solicitante concluído'
```

O endpoint de login retorna JSON com `token`, `tipo` (`Bearer`) e `expiraEmMs`. O cabeçalho usado nas chamadas autenticadas será `Authorization: Bearer <token>`.

## 4. Demonstrar acesso negado (403)

Um solicitante autenticado não tem permissão para executar a ação exclusiva de técnico. Tente assumir um chamado com o token da Ana:

```bash
curl -i -X PATCH "$BASE_URL/chamados/1/assumir" \
  -H "Authorization: Bearer $TOKEN_SOLICITANTE" \
  -H 'Content-Type: application/json' \
  -d '{"tecnicoId":3}'
```

Resultado esperado: **HTTP 403 Forbidden**, com JSON contendo `status: 403` e mensagem informando ausência de permissão. Essa chamada é apenas para demonstrar a autorização; não conclui nenhuma alteração no chamado.

A diferença é: uma requisição protegida sem token (ou com token inválido) recebe **401 Unauthorized**; um usuário autenticado, mas sem o perfil exigido, recebe **403 Forbidden**. Para conferir o 401, faça uma consulta sem o cabeçalho de autorização:

```bash
curl -i "$BASE_URL/chamados"
```

## 5. Abrir um chamado

A Ana abre chamado na categoria `1` (Computadores e projetores). O serviço retorna o registro criado; o `jq` guarda o ID para os próximos passos:

```bash
export CHAMADO_ID=$(curl -sS -X POST "$BASE_URL/chamados" \
  -H "Authorization: Bearer $TOKEN_SOLICITANTE" \
  -H 'Content-Type: application/json' \
  -d '{
    "titulo":"Projetor sem imagem",
    "descricao":"O projetor da sala 10 liga, mas não exibe imagem.",
    "local":"Bloco A, sala 10",
    "categoriaId":1,
    "solicitanteId":1
  }' | jq -r '.id')
```

Confira o ID e o estado inicial `ABERTO`:

```bash
echo "Chamado criado: $CHAMADO_ID"
curl -sS "$BASE_URL/chamados/$CHAMADO_ID" \
  -H "Authorization: Bearer $TOKEN_SOLICITANTE" | jq '{id, titulo, status, solicitanteId, categoriaId}'
```

Esperado: criação bem-sucedida (HTTP `201`) e status `ABERTO`. Se `CHAMADO_ID` ficar vazio ou `null`, verifique o corpo de erro antes de continuar.

## 6. Fazer login como técnica

```bash
export TOKEN_TECNICO=$(curl -sS -X POST "$BASE_URL/auth/login" \
  -H 'Content-Type: application/json' \
  -d '{"email":"carla.tecnica@ifrn.edu.br","senha":"Senha@123"}' \
  | jq -r '.token')

test -n "$TOKEN_TECNICO" && echo 'Login da técnica concluído'
```

Carla (ID `3`) pertence ao setor COTIC, compatível com a categoria escolhida. O JWT da técnica é necessário para assumir, interagir e resolver o chamado.

## 7. Técnica assume o chamado

```bash
curl -i -X PATCH "$BASE_URL/chamados/$CHAMADO_ID/assumir" \
  -H "Authorization: Bearer $TOKEN_TECNICO" \
  -H 'Content-Type: application/json' \
  -d '{"tecnicoId":3}'
```

Esperado: HTTP `200`; confira no corpo o status `EM_ATENDIMENTO` e `tecnicoId: 3`. Somente um técnico do setor da categoria pode assumir o chamado.

## 8. Registrar uma interação

A técnica registra uma atualização no atendimento:

```bash
curl -i -X POST "$BASE_URL/chamados/$CHAMADO_ID/interacoes" \
  -H "Authorization: Bearer $TOKEN_TECNICO" \
  -H 'Content-Type: application/json' \
  -d '{
    "autorId":3,
    "texto":"Iniciei a verificação do equipamento."
  }'
```

Esperado: HTTP `201`. O autor informado deve corresponder ao usuário autenticado e participante do chamado.

## 9. Encerrar (resolver) o chamado

Informe a técnica atribuída e uma solução não vazia:

```bash
curl -i -X PATCH "$BASE_URL/chamados/$CHAMADO_ID/resolver" \
  -H "Authorization: Bearer $TOKEN_TECNICO" \
  -H 'Content-Type: application/json' \
  -d '{
    "tecnicoId":3,
    "solucao":"Cabo HDMI substituído e imagem restaurada."
  }'
```

Esperado: HTTP `200` e status `RESOLVIDO`. A solução é obrigatória e apenas o técnico atribuído pode resolver.

Confirme o estado final e a interação:

```bash
curl -sS "$BASE_URL/chamados/$CHAMADO_ID" \
  -H "Authorization: Bearer $TOKEN_TECNICO" | jq '{id, status, tecnicoId, solucao, interacoes}'
```

Chamados encerrados não aceitam novas alterações ou interações.

## 10. Encerrar os serviços

No terminal que está acompanhando os logs, pressione `Ctrl+C` se estiver em primeiro plano. Depois, na raiz do projeto:

```bash
docker compose down
```

O volume do PostgreSQL é mantido para a próxima execução. Para remover também os dados persistidos, confirme que não precisa deles e rode `docker compose down --volumes`.

## Resumo dos resultados esperados

| Ação | Perfil autenticado | Resultado esperado |
| ---- | ------------------ | ------------------ |
| `POST /auth/login` | Público | `200` e token JWT |
| `PATCH /chamados/{id}/assumir` sem token | Nenhum | `401 Unauthorized` |
| `PATCH /chamados/{id}/assumir` com token de solicitante | SOLICITANTE | `403 Forbidden` |
| `POST /chamados` | SOLICITANTE | `201 Created`, status `ABERTO` |
| `PATCH /chamados/{id}/assumir` | TECNICO | `200 OK`, status `EM_ATENDIMENTO` |
| `POST /chamados/{id}/interacoes` | TECNICO | `201 Created` |
| `PATCH /chamados/{id}/resolver` | TECNICO atribuído | `200 OK`, status `RESOLVIDO` |
