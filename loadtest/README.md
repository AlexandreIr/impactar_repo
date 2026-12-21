# Teste de carga (k6)

Sprint 6, plano B (`claude/sprint-6.md`). Simula professores usando a área do aluno: entrar, abrir a home, um curso e uma aula (salvando a posição do vídeo a cada 15 s, como o player) e, às vezes, anotações, certificados e avisos.

## O que ele mede (e o que não mede)

- **Mede:** tempo de resposta e erros das telas principais com muitos professores ao mesmo tempo; consultas lentas ou travas no banco; se a sessão (renovação a cada 15 min) aguenta.
- **Não mede a capacidade da produção.** Homologação roda em planos gratuitos (Render 512 MB, Neon com limite de computação). O objetivo aqui é achar gargalos no código. A capacidade real se mede na AWS (Sprint 7), com o mesmo script.
- Não simula a conexão de sessão em tempo real (`/auth/session/events`), que cada aba aberta mantém. Na AWS, olhar o número de conexões abertas no ALB.
- **Nunca conclui aulas:** concluir pode emitir certificado e mandar e-mail.

## Perfis

| Perfil | Usuários ao mesmo tempo | Duração | Para quê |
|---|---|---|---|
| `smoke` | 1 | ~3 min | Conferir script, contas e ambiente. **Sempre rodar antes** |
| `load` | 50 (~10% dos 500 da primeira onda) | ~15 min | Comportamento no pico esperado |
| `stress` | 150 (3x o pico) | ~16 min | Onde começa a degradar |

**Metas em homologação:** menos de 1% de erros e 95% das respostas abaixo de 1,5 s (home, curso, aula) e 1 s (posição do vídeo). Na AWS, apertar para 500 ms.

## Preparação (uma vez)

1. **Instalar o k6:** https://grafana.com/docs/k6/latest/set-up/install-k6/ (Windows: `winget install k6`).
2. **Criar as contas de teste** em Usuários → Importar (todas entram como aluno). Use o seu e-mail com `+`, que chega na mesma caixa: `seuemail+carga01@gmail.com` … `+carga10`. Cada conta gasta 1 e-mail de boas-vindas da cota do Brevo.
   - `load`: **10 contas** (o limite é 5 logins por conta a cada 15 min).
   - `stress`: 10 contas e o rate limiting desligado durante o teste (passo 5).
3. **Primeiro acesso de todas de uma vez:** monte `first-access.json` com e-mail e a senha que chegou em cada boas-vindas, e rode:
   ```bash
   cd loadtest
   k6 run -e BASE_URL=https://<front-de-homologacao> -e ACCOUNTS_FILE=./first-access.json -e NEW_PASSWORD='<senha comum>' prepare.js
   ```
   Aceita o termo e troca a senha de cada conta.
4. Copie `accounts.example.json` para `accounts.json` com os mesmos e-mails e a senha comum. Os dois arquivos ficam fora do Git.
5. **Só para o `stress`:** no Render, `RATE_LIMIT_ENABLED=false` → salvar (reinicia a API). **Voltar para `true` ao terminar.**

Os cursos: cada conta se matricula sozinha no primeiro curso disponível na primeira execução (fica matriculada).

## Rodar

```bash
cd loadtest
# 1. Sempre primeiro
k6 run -e BASE_URL=https://<front-de-homologacao> -e PROFILE=smoke journey.js

# 2. Pico esperado
k6 run -e BASE_URL=https://<front-de-homologacao> -e PROFILE=load --summary-export=results/load.json journey.js
```

- **Antes:** abra a plataforma no navegador e espere carregar (o Render gratuito dorme e leva ~50 s para acordar).
- **Horário:** fora do uso real da homologação. Avise quem estiver testando: a plataforma fica lenta durante o teste.
- **Parar no meio:** Ctrl+C.

## Ler o resultado

No fim, o k6 mostra uma tabela. O que olhar:

| Linha | Bom | Atenção |
|---|---|---|
| `checks` | 100% | Abaixo de 99%: alguma tela devolveu erro |
| `http_req_failed` | 0% | Acima de 1% |
| `{ name:GET /learning/home }` etc. | p(95) abaixo da meta | Acima: tela lenta |
| `login 200` falhando | — | Rate limiting (contas a mais ou passo 5) |

Linhas com ✗ furaram a meta. Junto, vale olhar o Sentry (erros) e o Neon (Monitoring: CPU e conexões) no mesmo horário. Mande o resumo (ou o `results/load.json`) para análise.
