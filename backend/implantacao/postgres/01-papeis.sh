#!/bin/sh
# Papéis do banco, criados uma única vez, na primeira inicialização do volume (docker-entrypoint-initdb.d).
#
#   postgres         superusuário da imagem; só para manutenção, nunca usado pela aplicação
#   nexopublico      dono do banco e dos esquemas; usado só pelo Flyway (migrações). Sem superusuário: as
#                    extensões usadas (pg_trgm, unaccent) são "trusted" e o dono do banco pode criá-las
#   nexopublico_app  conexão da aplicação: lê e escreve dados, sem criar nem alterar objetos
#
# Os privilégios do papel da aplicação valem para o que o dono criar depois (ALTER DEFAULT PRIVILEGES):
# os esquemas e tabelas ainda não existem aqui; quem os cria é o Flyway, na primeira subida do backend.
set -eu

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
     -v dono_senha="$NEXO_DB_PASSWORD" -v app_senha="$NEXO_DB_APP_PASSWORD" <<'SQL'
CREATE ROLE nexopublico LOGIN PASSWORD :'dono_senha' NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION;
ALTER DATABASE nexopublico OWNER TO nexopublico;
ALTER SCHEMA public OWNER TO nexopublico;

CREATE ROLE nexopublico_app LOGIN PASSWORD :'app_senha' NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION;
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
ALTER DEFAULT PRIVILEGES FOR ROLE nexopublico GRANT USAGE ON SCHEMAS TO nexopublico_app;
ALTER DEFAULT PRIVILEGES FOR ROLE nexopublico GRANT SELECT, INSERT, UPDATE, DELETE, TRUNCATE ON TABLES TO nexopublico_app;
ALTER DEFAULT PRIVILEGES FOR ROLE nexopublico GRANT USAGE, SELECT, UPDATE ON SEQUENCES TO nexopublico_app;

-- Custo de cada consulta (compose.yaml carrega a biblioteca). Não é "trusted": só o superusuário cria a extensão.
CREATE EXTENSION IF NOT EXISTS pg_stat_statements;
SQL
