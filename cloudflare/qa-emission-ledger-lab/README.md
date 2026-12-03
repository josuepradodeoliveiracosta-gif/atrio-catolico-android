# Registro de emissões — laboratório validado, inativo

Issue #517. Consolidação para revisão, não rota operacional. Base main 8f97cbbc4e93b065738c5622325a6003a583d6f2. Código e testes copiados byte a byte de f7d3318f85932d30a8932e0762fc26c2cf2c9b46 (PR #557), que incorpora a base #543 e a correção de compatibilidade da #545. O workflow já está registrado na main pela #544; não alterado aqui. Nenhum APK, signing, produção, deploy, banco novo, permissão ou autorização de emissão neste diff.

## Estado confirmado em 02/12/2026

- Run 47012935077, job 143935170179, tentativa 1, workflow_dispatch, branch qa/emission-d1-lab, SHA 72de9397df6c43e09a3f9decc86b5ac59dcdf2fe. 8/8 HTTP: 403 anônimo, 403 audiência, 403 assinatura, 403 payload, 404 consulta inicial, 201 criação, 409 replay, 200 consulta própria. LAB_TEST_PASS; zero artefatos; sonda push ignorada.
- Worker blob fd6343c3bd54ebaad1c902e89ea509d705d2f436, data 2026-12-02 e flag fetch_redirect_error. D1 antes/depois 1→2 registros sintéticos, exatamente uma reserva da rodada de teste, duas receipts distintas, registro anterior preservado por hash, tabela e três triggers intactos. Política {}, workers.dev e previews false, binding exclusivo. Rodada fictícia já consumida; não repetir.
- Evidências anteriores: #545 registra regressão JWKS/flag; #557 registra POST vazio 403→201; 11 grupos Node/SQLite locais relatados. O teste real prova o fluxo HTTP e persistência, não concorrência de vários runs reais pelo Worker nem imunidade a administrador/restore. Teste D1 concorrente anterior foi diretamente pela API; teste concorrente local usa SQLite síncrono.
- OIDC exige subject imutável repo:OWNER@OWNER-ID/REPO@REPO-ID:ref:REF, owner/repo IDs, claims exatos e validade temporal; não aceitar subject legado. Endpoint e audiência somente lab. POST só cria com identidade autorizada e corpo de zero bytes comprovado; GET da mesma identidade apenas consulta; replay bloqueado. SQL parametrizado, round/run/receipt únicos e triggers de imutabilidade. Não há reset, sign ou emissão real.
- Configuração exemplo inativa; não transformar em configuração de deploy. Não reutilizar D1 lab para emissões operacionais nem executar schema nele novamente.
- Histórico original preservado na #543; [correção POST](EMPTY-POST.md) é registro histórico. Evidências atuais: https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/557#issuecomment-7364575603 e https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/543#issuecomment-7364576260.

## Revisão

Ler [plano de integração supervisionada](../../docs/qa-homologacao/QA-LEDGER-INTEGRACAO-SUPERVISIONADA.md). Teste offline previsto: node --test cloudflare/qa-emission-ledger-lab/index.test.mjs cloudflare/qa-emission-ledger-lab/body.test.mjs com Node 22 compatível com node:sqlite. Não executar deploy. Fonte oficial: https://docs.github.com/en/actions/reference/security/oidc e https://developers.cloudflare.com/d1/reference/time-travel/.
