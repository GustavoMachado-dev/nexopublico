# Medição de desempenho

Scripts para medir o servidor do site com o backend real e comparar duas versões do frontend. Sem dependências
além do Node e do Chrome instalados.

| Script       | O que faz                                                                                              |
| ------------ | ------------------------------------------------------------------------------------------------------ |
| `proxy.mjs`  | Proxy entre o site e a API: conta chamadas em voo (pico, média, p95), latência e chamadas por tipo     |
| `load.mjs`   | Gerador de carga em laço fechado (N usuários) e, opcionalmente, uma sonda de consumidor externo da API |
| `vitals.mjs` | Web Vitals (TTFB, FCP, LCP, CLS, TBT, bytes) no Chrome headless, perfis desktop e CPU 4× mais lenta    |
| `charts.mjs` | Gráficos SVG dos resultados (antes × depois) para comparar versões                                     |

## Roteiro

1. Backend (pasta `backend/`, depois de `./mvnw -DskipTests package`), com os dados locais num PostgreSQL já rodando
   e limites altos (a sonda chama a API sem credencial):
   `SPRING_DOCKER_COMPOSE_ENABLED=false NEXO_INTERNO_SENHA=bench NEXO_LIMITE_POR_MINUTO=1000000 NEXO_LIMITE_RAJADA=1000000 java -jar target/nexopublico-0.0.1-SNAPSHOT.jar`
2. Proxy (pasta `frontend/`, como os passos seguintes): `node tools/bench/proxy.mjs --listen 8090 --target http://localhost:8080`
3. Cada versão do frontend com `npm run build` e depois
   `PORT=3101 NODE_ENV=production NEXO_API_URL=http://localhost:8090 NEXO_INTERNO_SENHA=bench npm start` (uma porta
   por versão; a versão anterior extraída com `git archive <commit> frontend | tar -x -C <pasta>` e o mesmo
   `node_modules`).
4. Para cada cenário: `curl localhost:8090/__reset`, depois `node tools/bench/load.mjs --base http://localhost:3101 …`
   e `curl localhost:8090/__stats`. Alternar as versões (A B A B) dilui efeitos de ordem e de cache. As opções de
   cada script estão no comentário de abertura do arquivo.

Cenários usados nas medições:

| Cenário  | Usuários | Duração | Extra                                                                  |
| -------- | -------- | ------- | ---------------------------------------------------------------------- |
| normal   | 8        | 40 s    | —                                                                      |
| pico     | 200      | 40 s    | sonda `GET /api/deputados?itens=10` a 10 req/s, direto na API          |
| overhead | 1        | 30 s    | só `/termos` (dados compartilhados em cache: mede o custo do servidor) |

Os números dependem da máquina: compare versões na mesma máquina e na mesma sessão, nunca entre máquinas.
