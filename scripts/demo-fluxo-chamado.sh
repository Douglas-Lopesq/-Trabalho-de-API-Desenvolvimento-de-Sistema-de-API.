#!/usr/bin/env bash
set -Eeuo pipefail

BASE_URL="${BASE_URL:-http://localhost:8080}"
SOLICITANTE_ID="${SOLICITANTE_ID:-1}"
SOLICITANTE_EMAIL="${SOLICITANTE_EMAIL:-ana.solicitante@ifrn.edu.br}"
SOLICITANTE_SENHA="${SOLICITANTE_SENHA:-Senha@123}"
TECNICO_ID="${TECNICO_ID:-3}"
TECNICO_EMAIL="${TECNICO_EMAIL:-carla.tecnica@ifrn.edu.br}"
TECNICO_SENHA="${TECNICO_SENHA:-Senha@123}"
CATEGORIA_ID="${CATEGORIA_ID:-1}"

START_COMPOSE=true
if [[ "${1:-}" == "--no-start" ]]; then
  START_COMPOSE=false
elif [[ $# -gt 0 ]]; then
  echo "Uso: $0 [--no-start]" >&2
  exit 2
fi

for dependency in curl jq; do
  if ! command -v "$dependency" >/dev/null 2>&1; then
    echo "Erro: '$dependency' precisa estar instalado." >&2
    exit 2
  fi
done

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="$(cd -- "$SCRIPT_DIR/.." && pwd)"
RESPONSE_FILE="$(mktemp)"
cleanup() { rm -f "$RESPONSE_FILE"; }
trap cleanup EXIT

fail() {
  echo "ERRO: $*" >&2
  exit 1
}

if [[ "$START_COMPOSE" == true ]]; then
  command -v docker >/dev/null 2>&1 || fail "Docker não encontrado. Instale e inicie o Docker Engine."
  docker compose version >/dev/null 2>&1 || fail "Docker Compose v2 não está disponível."
  echo "==> Subindo API e PostgreSQL com Docker Compose..."
  docker compose -f "$PROJECT_DIR/docker-compose.yml" up --build -d
fi

printf '==> Aguardando a API em %s' "$BASE_URL"
ready=false
for _ in {1..60}; do
  http_code="$(curl -sS -o /dev/null -w '%{http_code}' "$BASE_URL/auth/login" || true)"
  if [[ "$http_code" == "405" ]]; then
    ready=true
    break
  fi
  if [[ "$http_code" != "000" && "$http_code" -lt 500 ]]; then
    ready=true
    break
  fi
  printf '.'
  sleep 2
done
echo
[[ "$ready" == true ]] || fail "API não respondeu após 120 segundos. Verifique: docker compose logs db api"

api_request() {
  local expected_status="$1" method="$2" path="$3" token="$4" payload="${5:-}"
  local actual_status
  local -a curl_args=(-sS -o "$RESPONSE_FILE" -w '%{http_code}' -X "$method" -H 'Accept: application/json')

  if [[ -n "$token" ]]; then
    curl_args+=(-H "Authorization: Bearer $token")
  fi
  if [[ -n "$payload" ]]; then
    curl_args+=(-H 'Content-Type: application/json' --data "$payload")
  fi

  actual_status="$(curl "${curl_args[@]}" "$BASE_URL$path")" || fail "Falha de rede em $method $path"
  if [[ "$actual_status" != "$expected_status" ]]; then
    echo "Esperado HTTP $expected_status, recebido HTTP $actual_status em $method $path." >&2
    jq . "$RESPONSE_FILE" >&2 2>/dev/null || cat "$RESPONSE_FILE" >&2
    exit 1
  fi
}

echo "==> Testando acesso sem token (esperado: 401)..."
api_request 401 GET /chamados ''
echo "    HTTP 401 confirmado: $(jq -r '.mensagem // "sem autorização"' "$RESPONSE_FILE")"

echo "==> Login do solicitante..."
LOGIN_SOLICITANTE="$(jq -cn --arg email "$SOLICITANTE_EMAIL" --arg senha "$SOLICITANTE_SENHA" \
  '{email: $email, senha: $senha}')"
api_request 200 POST /auth/login '' \
  "$LOGIN_SOLICITANTE"
TOKEN_SOLICITANTE="$(jq -er '.token | select(type == "string" and length > 0)' "$RESPONSE_FILE")" \
  || fail "Login do solicitante não retornou token."
echo "    Login concluído (token ocultado)."

echo "==> Abrindo chamado..."
api_request 201 POST /chamados "$TOKEN_SOLICITANTE" \
  "{\"titulo\":\"Demonstração Docker - projetor\",\"descricao\":\"Projetor liga, mas não exibe imagem.\",\"local\":\"Bloco A, sala 10\",\"categoriaId\":$CATEGORIA_ID,\"solicitanteId\":$SOLICITANTE_ID}"
CHAMADO_ID="$(jq -er '.id | select(. != null)' "$RESPONSE_FILE")" \
  || fail "A resposta de abertura não contém o ID do chamado."
[[ "$(jq -r '.status' "$RESPONSE_FILE")" == "ABERTO" ]] \
  || fail "O chamado criado não ficou no estado ABERTO."
echo "    Chamado $CHAMADO_ID criado com status ABERTO."

echo "==> Testando perfil insuficiente (esperado: 403)..."
api_request 403 PATCH "/chamados/$CHAMADO_ID/assumir" "$TOKEN_SOLICITANTE" \
  "{\"tecnicoId\":$TECNICO_ID}"
echo "    HTTP 403 confirmado: $(jq -r '.mensagem // "acesso negado"' "$RESPONSE_FILE")"

echo "==> Login da técnica..."
LOGIN_TECNICO="$(jq -cn --arg email "$TECNICO_EMAIL" --arg senha "$TECNICO_SENHA" \
  '{email: $email, senha: $senha}')"
api_request 200 POST /auth/login '' \
  "$LOGIN_TECNICO"
TOKEN_TECNICO="$(jq -er '.token | select(type == "string" and length > 0)' "$RESPONSE_FILE")" \
  || fail "Login da técnica não retornou token."
echo "    Login concluído (token ocultado)."

echo "==> Técnica assumindo chamado..."
api_request 200 PATCH "/chamados/$CHAMADO_ID/assumir" "$TOKEN_TECNICO" \
  "{\"tecnicoId\":$TECNICO_ID}"
[[ "$(jq -r '.status' "$RESPONSE_FILE")" == "EM_ATENDIMENTO" ]] \
  || fail "O chamado não passou para EM_ATENDIMENTO."
echo "    Chamado em atendimento pela técnica $TECNICO_ID."

echo "==> Registrando interação..."
api_request 201 POST "/chamados/$CHAMADO_ID/interacoes" "$TOKEN_TECNICO" \
  "{\"autorId\":$TECNICO_ID,\"texto\":\"Iniciei a verificação do equipamento.\"}"
echo "    Interação registrada."

echo "==> Resolvendo chamado..."
api_request 200 PATCH "/chamados/$CHAMADO_ID/resolver" "$TOKEN_TECNICO" \
  "{\"tecnicoId\":$TECNICO_ID,\"solucao\":\"Cabo HDMI substituído e imagem restaurada.\"}"
[[ "$(jq -r '.status' "$RESPONSE_FILE")" == "RESOLVIDO" ]] \
  || fail "O chamado não passou para RESOLVIDO."
echo "    Chamado encerrado como RESOLVIDO."

echo "==> Fluxo concluído. Resumo final:"
jq '{id, titulo, status, solicitanteId, tecnicoId, solucao, interacoes}' "$RESPONSE_FILE"
echo ""
echo "Os serviços continuam ativos. Para pará-los, execute: docker compose down"
