# Átrio Feed 2.0 — M0: preparação e auditoria

Data: 30/11/2026. Issue [#517](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/issues/517).
**Estado atualizado em 01/12/2026: M0 concluído (1/6 marcos; 10% ponderado).** Consulte a matriz de encerramento ao final. As pendências históricas abaixo foram reavaliadas pelas evidências posteriores. Não é homologação nem autorização de produção.

## Referências

- Produto main: `b9d922b2dd7e238c5e975620e9af9ad83c9aeddf`, Gradle 0.20.4 / versionCode 39, minSdk 26, Kotlin/Compose BOM 2025.12.00, Firebase BOM 35.0.2. Versão instalada e build não verificados.
- Protocolo: `fc14abed9ffe05d4574ae4fb650c739747a67b93`; biblioteca piloto: `15998e26683eb614a4ec9bf49ffe6b9dc0bbed81`.
- Skills: Maestro (coordenação), Conhecimento (licenças), Engenharia (compatibilidade), Segurança (privacidade e dependências), Qualidade (baseline/QA).
- [CommunityNewsFeed.kt](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/b9d922b2dd7e238c5e975620e9af9ad83c9aeddf/app/src/main/java/br/com/atriocatolico/CommunityNewsFeed.kt) (blob 78ab2aa3a2a860f5da1b5972163a28a1b4ea4be3); [regras](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/b9d922b2dd7e238c5e975620e9af9ad83c9aeddf/firestore.rules); [inventário jurídico](../juridico/INVENTARIO-LICENCAS-TERCEIROS-2026-11-09.md).

## Inventário seletivo — código de referência, não importado

| Origem fixada e componente inspecionado | Licença / condição | Decisão e risco |
|---|---|---|
| [Tootsie StatusCard.kt](https://github.com/pfitzer/Tootsie/blob/27cc6f701c41644a8548d7b0275d9c65861b899e/app/src/main/java/com/pfitzer/tootsie/presentation/components/status/StatusCard.kt) (blob 1c9e3e9ca464b291baee440daf402c3f952c240a) e [StatusActions.kt](https://github.com/pfitzer/Tootsie/blob/27cc6f701c41644a8548d7b0275d9c65861b899e/app/src/main/java/com/pfitzer/tootsie/presentation/components/status/StatusActions.kt) (2e9aff396695819fddec1a8e969dd7aa24a08176) | [MIT](https://github.com/pfitzer/Tootsie/blob/27cc6f701c41644a8548d7b0275d9c65861b899e/LICENSE); preservar copyright e licença se copiar | Estudar StatusHeader, StatusContent e ActionButton/semântica; implementar componentes próprios usando modelos, temas e callbacks do Átrio. Não importar Status, API Mastodon, Room, Hilt, recursos nem Coil 2 automaticamente. Compose/Kotlin externos mais recentes. |
| [JetNews PostCards.kt](https://github.com/android/compose-samples/blob/c7a01f04dcd2010935a1e11bec3da5c59f55f6a2/JetNews/app/src/main/java/com/example/jetnews/ui/home/PostCards.kt) (57cafe7f462fb56a0308bbe29cdafcfa79fbe362) | [Apache-2.0](https://github.com/android/compose-samples/blob/c7a01f04dcd2010935a1e11bec3da5c59f55f6a2/LICENSE), cabeçalho AOSP no arquivo; [ASSETS_LICENSE](https://github.com/android/compose-samples/blob/c7a01f04dcd2010935a1e11bec3da5c59f55f6a2/JetNews/ASSETS_LICENSE) distingue fontes OFL | PostTitle, AuthorAndReadTime, PostCardSimple: adaptar hierarquia, sem importar imagens, fontes, dados de exemplo, PostImage ou modelo externo. |
| [Now in Android ForYouViewModel.kt](https://github.com/android/nowinandroid/blob/2982e63cb691ad49cd009aab43dc206fee6699c2/feature/foryou/impl/src/main/kotlin/com/google/samples/apps/nowinandroid/feature/foryou/impl/ForYouViewModel.kt) (b6bd122c344ec1d88716a7cedd4e05fec7fe6c68) e [NewsResourceCard.kt](https://github.com/android/nowinandroid/blob/2982e63cb691ad49cd009aab43dc206fee6699c2/core/ui/src/main/kotlin/com/google/samples/apps/nowinandroid/core/ui/NewsResourceCard.kt) (862aec6b21947b25fa3cf9d2c276c4df81db6e0f) | [Apache-2.0](https://github.com/android/nowinandroid/blob/2982e63cb691ad49cd009aab43dc206fee6699c2/LICENSE); cabeçalhos AOSP | Padrões de estado/StateFlow, callbacks e cartões; sem importar Hilt, analytics, sincronização offline ou navegação completa. |
| [Coil README](https://github.com/coil-kt/coil/blob/a9e64a2f399040cff5a7d6251438a1ec1e841bef/README.md) | [Apache-2.0](https://github.com/coil-kt/coil/blob/a9e64a2f399040cff5a7d6251438a1ec1e841bef/LICENSE.txt) | Candidatos Maven coil-compose e, só se necessário, coil-network-okhttp. README aponta 3.6.3, não versão homologada. Imagens atuais são Blob Firestore; não tornar privadas em URLs públicas. Avaliar cache por usuário e invalidação. |
| [Paging Compose build.gradle](https://github.com/androidx/androidx/blob/7e27abf68d6ac6f8948e90a67e3da9a9f301be56/paging/paging-compose/build.gradle) | [Apache-2.0](https://github.com/androidx/androidx/blob/7e27abf68d6ac6f8948e90a67e3da9a9f301be56/LICENSE.txt), cabeçalho AOSP | paging-compose/paging-common; fonte usa runtime 1.9.0 e UI 1.10.0. Selecionar release estável compatível somente após comparar cursores nativos. Não importar monorepo. |
| [Media3](https://github.com/androidx/media/blob/8c6678b657ede1e7883fc164ef73ed483c7796c3/README.md) | [Apache-2.0](https://github.com/androidx/media/blob/8c6678b657ede1e7883fc164ef73ed483c7796c3/LICENSE) | Exoplayer/UI em expansão separada; codecs, conteúdo, armazenamento e licenças fora do M0 do núcleo. |
| [Instant](https://github.com/vinceglb/Instant/tree/c9f7ef097daecc26437873f01027aab74c3891b7) | [MIT](https://github.com/vinceglb/Instant/blob/c9f7ef097daecc26437873f01027aab74c3891b7/LICENSE) | Referência somente; stack antigo (push 2023), sem chaves, configurações, regras ou dependências copiadas. |
| [Bluesky](https://github.com/bluesky-social/social-app/tree/6c9b59db286f96b831932d46e45dfc1202f092bf) | [MIT](https://github.com/bluesky-social/social-app/blob/6c9b59db286f96b831932d46e45dfc1202f092bf/LICENSE), [ASSETS](https://github.com/bluesky-social/social-app/blob/6c9b59db286f96b831932d46e45dfc1202f092bf/ASSETS.md) | Referência funcional somente; não importar TS/React Native, ícones licenciados exclusivamente, ilustrações ou marcas. |

M1 deve começar com Compose/Material3 já disponíveis, sem dependência externa nova; código próprio orientado pelos padrões acima. Se cópia literal/substancial for necessária, registrar caminho, SHA, copyright, licença e NOTICE, mudanças e dependências. Nenhum código, asset ou biblioteca de terceiro incorporado agora. Antes de adicionar dependência: escolher release estável, resolver árvore Gradle da variante correta, inspecionar POM/AAR/JAR, licenças e avisos transitivos, consultar advisories para versões exatas, verificar minSdk e BOM, custo e tamanho do APK. Bloquear componente com licença incompatível, vulnerabilidade relevante não tratada ou provenance incerta. Não afirmar que não há vulnerabilidades: resolução e varredura não executadas.

## Concorrência — arquivos de PR consultados

| PR | Resultado observado | Restrição de escopo |
|---|---|---|
| #505 | 6 arquivos; OnlineAtrioApp.kt, AtrioNavigationPreview.kt, app/build.gradle.kts e testes | Não alterar navegação/Gradle sem revalidar |
| #507 | 1 workflow de QA da navegação | Preservar evidências |
| #508 | 3 arquivos de workflow/modelo sintético de regras | Não confundir modelo sintético com regras publicadas |
| #292 | 2 arquivos de calendário litúrgico e teste | Preservar WelcomeBanner |
| #492 | 36 arquivos; OnlineAtrioApp.kt, ProfileTimeline.kt, RemoteProfileAvatar.kt, BadgeUi.kt, BlockedMembers.kt e outros | Coordenar interfaces de perfil, avatar, bloqueios e selos |
| #485 | 117 arquivos em duas páginas; ModerationScreen.kt, painéis e Worker Guardião/QA | Preservar contratos de denúncia e moderação; não tocar Worker |

Nenhuma dessas comparações autoriza merge. Reconsultar diffs e SHA antes de cada PR de implementação. Nenhuma mudança concorrente alterada nesta entrega.

## Baseline estrutural reproduzível (não é benchmark de execução)

Leitura estática no SHA fixado: CommunityNewsFeed.kt linhas 41–55, 73–130, 184–218 e 224–245. Verificação de 12 predicados de presença do código executada nesta sessão: inicial 20, incremento 20, limit(visibleCount), laço por amigo, laço por canal seguido, consulta geral de canais, duas consultas de amizade, descarte cache não confirmado, chaves estáveis, deduplicação por ID, desempate por ID e remoção de listener no dispose. 12/12 encontrados. Não são testes funcionais.

Com N amigos elegíveis em Recentes e N canais elegíveis em Seguindo (tela sem detalhe), listeners de listas = N+3 ou N+1, respectivamente, incluindo consultas de relacionamento; limites agregados de publicações = (N+1)*L ou N*L. L=20,40,60. Não incluem listeners adicionais por cartão (perfil, canal e imagem), documentos de relacionamento, custo de índices, reconexão, cache ou leitura efetiva.

| N | Listeners Recentes/Seguindo | Limites Recentes 20/40/60 | Limites Seguindo 20/40/60 |
|---:|---:|---:|---:|
| 0 | 3/1 | 20/40/60 | 0/0/0 |
| 1 | 4/2 | 40/80/120 | 20/40/60 |
| 5 | 8/6 | 120/240/360 | 100/200/300 |
| 20 | 23/21 | 420/840/1260 | 400/800/1200 |

Não estimar faturamento com essa tabela. Medidas de latência, frames, memória e operações reais de leitura: **não coletadas**. A busca atual se limita aos documentos obtidos; não alargar consulta privada por conveniência. Manter ordenação, deduplicação e invalidação de acesso.

## QA isolado e procedimento de medição

Base existente: [android-bots-ui.yml](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/b9d922b2dd7e238c5e975620e9af9ad83c9aeddf/.github/workflows/android-bots-ui.yml), workflow manual ou PR com caminhos de código específicos; somente leitura, Firebase Auth/Firestore emulados, API 35 x86_64 Pixel 4. [run-qa-android-emulator.sh](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/b9d922b2dd7e238c5e975620e9af9ad83c9aeddf/scripts/run-qa-android-emulator.sh) exige qaGeral e demo-atrio-v11 para bots. Não usar variante remota, produção, push ou assinatura oficial. Não disparar workflow que publique ou altere serviços. [AtrioNavigationPreviewEmulatorUiTest](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/b9d922b2dd7e238c5e975620e9af9ad83c9aeddf/app/src/androidTest/java/br/com/atriocatolico/AtrioNavigationPreviewEmulatorUiTest.kt) habilita community_feed no emulador e espera atrio-community-feed; workflow qa-navigation-preview é restrito a outra branch, não reutilizar a branch concorrente. [feed-publications.test.mjs](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/b9d922b2dd7e238c5e975620e9af9ad83c9aeddf/tests/security/feed-publications.test.mjs) contém fixtures sintéticas e testes de regras. Não confundir teste de home legado com feed de comunidade.

Protocolo proposto para execução por operador/Codex com Android SDK e emulador:
1. Checkout limpo do SHA base; confirmar Java 17, Gradle 8.13 conforme workflow, SDK, ADB, dependências npm e isolamento do projeto demo-atrio-v11. Confirmar que a configuração de produção está ausente e que o ambiente é qaGeral, sem modo remoto/push. Não desativar controles existentes.
2. Usar script/workflow existente para preparar emuladores. Executar suite focal de regras com fixtures sintéticas (a partir de tests/security, após npm ci e node prepare.mjs, firebase emulators:exec --only firestore --project demo-atrio-v11 com node feed-publications.test.mjs). Conferir precondições do script e abortar se endpoint não for local.
3. Preparar fixture de desempenho separada, deterministicamente: usuário leitor + 0/1/5/20 amigos aceitos ou canais seguidos, 60 publicações por fonte, IDs e timestamps fixos, datas empatadas, bloqueado, não amigo, pergunta, conteúdo sem imagem/com imagem. Ativar feed apenas no emulador. Medir Recentes e Seguindo, carregamento inicial frio/quente, 2 ações Carregar mais, scroll padronizado, retorno do detalhe, reconexão, troca de conta. Validar que fixture não é vazia e feed correto está aberto.
4. Medir tempo até primeira publicação confirmada em milissegundos, p50/p95 em pelo menos 5 repetições por cenário; jank/frames e memória com ferramentas do Android, registrar dispositivo/API/refresh rate/condição de rede e procedimento. Contabilizar snapshots/listeners/documentos retornados ou operações via instrumentação do emulador, distinguir proxy de leituras faturáveis. Registrar amostras brutas sanitizadas, mediana e falhas; não fabricar medidas.
5. Executar negações reais no servidor emulado para não amigo em timeline, bloqueio de amizade, convidado, mídia de publicação não acessível, escrita por terceiro, denúncia/remoção e troca de conta; comparar estado persistido e eventos antes/depois. Em firestore.rules 1333–1342 e 1426–1458, canal publicado tem política de leitura distinta de timeline e filtro de bloqueados do feed também ocorre na UI: não alterar sem revisão e teste específico. Snapshot de cache descartado intencionalmente no feed, não relaxar proteção para offline.
6. Registrar SHA, variante, casos, comandos reais, logs/artefatos, métricas e resultados na #517. Só comparar candidato com mesma fixture, dispositivo, rede e protocolo. Se não houver executor, não marcar M0 concluído.

Preflight local desta sessão: Java, Node e Git disponíveis; ADB, Android Emulator, Gradle e gh ausentes, ANDROID_HOME vazio. Consulta de workflow runs de commit pelo conector retornou lista vazia (cobertura PR apenas); consulta específica de workflow rejeitada pelo conector, que não oferece disparo manual. Não há build/execução Android ou teste de regras comprovado nesta sessão. Não alterar workflow para forçar CI e não iniciar custos/infraestrutura.

## Rollback, aceite e próximos passos

Estratégia: preservar feed anterior, usar mudanças isoladas e reversíveis, PR por responsabilidade; na QA experimental, possibilidade de retornar ao componente anterior sem migração destrutiva. Se houver regressão, suspender candidata e revisar revert/rollback; nunca force push ou apagar backups. Mudança de regras, arquitetura relevante, deploy, merge e publicação exigem autorização específica.

- [x] Seleção de componentes e referências/licenças principais; nenhuma cópia.
- [x] Mapeamento de PRs concorrentes e riscos.
- [x] Baseline estrutural e plano de medição.
- [x] Seleção de QA existente e pré-condições documentadas.
- [x] Rollback documentado.
- [ ] Ambiente QA executável preparado e confirmado; fixtures e baseline de desempenho medidos.
- [ ] Resolução/varredura das dependências efetivamente selecionadas antes de incorporação (nenhuma nova selecionada para o M1, não autoriza futuras adições).

Próximo: operador com executor Android autorizado rodar o protocolo no SHA fixado (ou revalidar se main avançar); anexar evidências à #517. M0 permanece não aceito, sem alteração de peso. Nenhuma mudança de código, permissões, produção ou Skills. Aprendizado: não equiparar baseline estrutural a benchmark; regra já coberta pelas Skills, sem proposta de mudança.


## Complemento — primeira linha de base empírica (30/11/2026, horário de Fortaleza)

[PR #519](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/519), HEAD original `88d89892ed03ead2db15570499d0477a49e0ec1f`, ref de teste `028705fceb55778fd8e321020b282ff125fda4e5` (main fixada acima). [Execução #46543809651, job bots #142289109968](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46543809651/job/142289109968), concluído success. [Artefato bots #15438562392](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46543809651/artifacts/15438562392), ZIP SHA-256 `595f1f64375747951d71334f2f58b08810aa2732ff98c3e63d31ae7d67b7959a`. Fonte: XML da suíte ThreeBotsOnlineEmulatorTest e logcat de feedM0BaselineIsolado dentro de qa-android-suite-results/ThreeBotsOnlineEmulatorTest. XML: 3 testes, 0 falhas, 0 erros, 0 ignorados; benchmark 282,449 s. Extraídos 96 registros FEED_M0_METRIC, reduzidos a 40 amostras e 8 resumos únicos (duplicatas idênticas por saída dupla). Confirmadas cinco repetições por cenário e correspondência dos resumos com amostras. Android API 35, sdk_gphone64_x86_64, 60 Hz, Firebase Auth/Firestore emuladores locais, variante qaGeral.

| Modo | Relações | Remontagem p50/p95 ms | Mediana paginação 1/2 ms | Documentos retornados por consultas de controle L=20/40/60 | PSS final mediana KiB | Frames acima do orçamento / total |
|---|---:|---:|---:|---:|---:|---:|
| Recentes | 0 | 259,2 / 818,1 | 1016,9 / 1499,9 | 20/40/60 | 243150 | 848/858 |
| Seguindo | 0 | 317,0 / 336,6 | não aplicável | 0/0/0 | 239869 | 32/35 |
| Recentes | 1 | 676,6 / 755,3 | 880,1 / 1366,6 | 40/80/120 | 243265 | 771/783 |
| Seguindo | 1 | 404,1 / 514,1 | 833,5 / 1416,6 | 20/40/60 | 246711 | 834/853 |
| Recentes | 5 | 362,8 / 504,9 | 966,7 / 1550,0 | 120/240/360 | 252412 | 775/784 |
| Seguindo | 5 | 611,2 / 636,0 | 1016,8 / 1666,9 | 100/200/300 | 246420 | 886/897 |
| Recentes | 20 | 918,5 / 2300,1 | 1720,4 / 2499,5 | 420/840/1260 | 262746 | 962/974 |
| Seguindo | 20 | 1138,9 / 2123,9 | 1733,1 / 2449,9 | 400/800/1200 | 254297 | 993/1010 |

Interpretação: tempo até texto visível inclui sincronização Compose e scroll; Seguindo 0 mede estado vazio. Com n=5 amostras p95 nearest-rank é o máximo; não inferir tendência estatística. PSS do processo inteiro, não memória exclusiva do feed. Frames da janela no emulador acima de 16,67 ms não equivalem a FPS físico nem diagnóstico isolado; zero relatos de métricas descartados. Contagem do servidor em consultas separadas confirma o modelo estrutural, não a cobrança real do Firestore nem o volume efetivo de listeners. Não há comparação com candidato nem ganho comprovado. Remontagem em processo existente não é cold start do processo; falta cenário frio real separado.

Job bots e interaction e job Firestore integrado concluíram success; workflow global falhou em [job profiles #142289110527](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46543809651/job/142289110527), teste ProfileLayoutUiTest.registrationWelcomeKeepsActionsReachableOnCompactScreenWithLargeText (diferença DpRect). Não comprovada causa ou relação com a mudança; preservar o módulo de cadastro/perfil fora do escopo, sem mascarar falha nem declarar CI geral verde. PR #518 documental teve todos os checks concluídos com success.

O benchmark aprovado também executou negações de leitura direta para bloqueado e não amigo. Complemento de retorno do detalhe, reconexão e troca de conta com negação de leitura de post/mídia e escrita, comparação dos documentos antes/depois, preparado na PR #519, commit `d22873f87aeb0594a39dc41a4591a4727e5aebf2`; ainda não validado no momento deste registro. Diff da PR: apenas dois arquivos androidTest (392 linhas adicionadas), nenhuma alteração do aplicativo, navegação, perfil, conversas, regras, dependências, Gradle ou workflows. Sem novo componente externo para M1, portanto nenhuma nova dependência selecionada a auditar nesta entrega; gate de licenças/vulnerabilidades permanece para futuras adições.

**Estado atualizado:** linha de base empírica inicial obtida; aceite M0 ainda pendente (0/6, 0%). Falta confirmar a execução dos casos complementares e a medição fria real conforme protocolo; avaliar falha de CI com responsável pelo módulo fora do escopo. Sem merge, deploy ou publicação. Não reduzir os critérios. Os estados anteriores deste documento são históricos.


## Complemento — repetição da baseline e validações de sessão

[Execução #46546452509](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46546452509) concluiu success nos quatro jobs (bots, interaction, profiles, Firestore integrado). HEAD da PR #519: `d22873f87aeb0594a39dc41a4591a4727e5aebf2`; merge ref efetivamente executada `70bd3f936d320c808d5415a4b99e00b9f7d43a19`; job bots #142298345672. Artefato [#15440166424](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46546452509/artifacts/15440166424), SHA-256 `6a79071bdfcd5dbda64b5e95fd4535589e6f98f6d83c789eb48c03a26612548d`. XML ThreeBotsOnlineEmulatorTest: 3 testes, 0 falhas, 0 erros, 0 ignorados; feedM0BaselineIsolado 252,302 s. Logcat contém 102 registros, deduplicados em 40 amostras, 8 resumos e 3 resultados complementares. Conferidas cinco amostras por cenário e concordância dos valores de resumo. O job profiles passou sem mudança no cadastro; causa da falha anterior não isolada.

| Modo | Relações | Remontagem p50/p95 ms | Mediana paginação 1/2 ms | Documentos de controle L=20/40/60 | PSS final mediana KiB | Frames acima do orçamento / total |
|---|---:|---:|---:|---:|---:|---:|
| Recentes | 0 | 219,5 / 811,9 | 866,7 / 1333,2 | 20/40/60 | 241067 | 826/859 |
| Seguindo | 0 | 291,4 / 327,5 | não aplicável | 0/0/0 | 242775 | 34/38 |
| Recentes | 1 | 236,4 / 723,5 | 750,1 / 1150,6 | 40/80/120 | 247720 | 732/756 |
| Seguindo | 1 | 446,0 / 547,0 | 766,4 / 1301,3 | 20/40/60 | 244879 | 825/859 |
| Recentes | 5 | 338,0 / 769,8 | 900,1 / 1333,4 | 120/240/360 | 247159 | 765/791 |
| Seguindo | 5 | 425,3 / 497,7 | 899,9 / 1400,0 | 100/200/300 | 253960 | 844/877 |
| Recentes | 20 | 813,0 / 1583,5 | 1500,1 / 2116,5 | 420/840/1260 | 263340 | 903/930 |
| Seguindo | 20 | 1061,3 / 1801,9 | 1637,3 / 2216,8 | 400/800/1200 | 255836 | 954/990 |

Zero relatos de métricas descartados. Duas séries com 40 amostras cada, mesmo código de produção; não são comparação A/B de melhoria. Mantêm-se os limites de interpretação da seção anterior.

Resultados explícitos FEED_M0_METRIC: detail-return=true; offline-reconnect=true; account-switch-denial=true, postAndMediaUnchanged=true. Validado retorno ao feed, ocultação do título privado durante desconexão, recuperação após reconexão, nova conta sem amizade sem título privado visível, negações de leitura de publicação/mídia e escrita, comparação dos campos persistidos da publicação/mídia antes/depois. Não equivale à troca de conta em toda a navegação, à verificação de todos os eventos do servidor ou à produção.

### Processo a frio — última medição focal preparada

PR #519, branch qa/feed-v2-m0-baseline-517. Commit `1b08e550925b102d6c3d44751949de2ee5878f58` acrescentou FeedM0ColdProcessTest.kt, scripts/measure-feed-m0-cold-qa.py e oito linhas no runner compartilhado scripts/run-qa-android-emulator.sh. Commit `c530853f6051de3fc16af35636ed2337d95bb9c0` corrigiu a perda acidental do modo executável 100755 do runner; diff final conferido, cinco arquivos de QA, nenhuma remoção de linhas nem alteração de código do produto. Sem mudança de workflows, dependências, regras ou navegação.

Execução prevista somente no grupo bots do CI QA Geral após suítes aprovadas e antes da mudança de regras do laboratório. Verifica pacote do APK e test APK, dispositivo emulado, endpoints loopback, ausência de configuração e credenciais de produção. Fixture sintética com 20 autores, 60 posts por fonte/destino e leitores para 0/1/5/20 relações. Para cada combinação Recentes/Seguindo e cinco repetições, force-stop apenas dos pacotes QA no AVD efêmero, invocação individual de instrumentação, confirmação de PID e tempo de início do processo distintos, autenticação local e feed real. Métricas: processo até conteúdo visível (inclui runner e login de teste), montagem até conteúdo visível. Não é cold start da MainActivity oficial nem cache de disco frio; não modificar a navegação para medir. Guardar JSON de amostras e resumo, sem dados de contas. Limpeza limitada às fixtures locais e restauração da configuração emulada. Falha de coleta deve falhar o job. Nova execução [#46548999816](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46548999816) ainda pendente na consulta. A alteração do script compartilhado aciona também checks de outras suítes, que não serão alteradas; observar tempo e eventuais regressões. Não houve execução local ou validação empírica desse último teste ainda.

**Estado M0:** baseline quente repetida e cenários complementares comprovados; falta resultado verificável da medição fria focal, sem redução do critério. Sem nova biblioteca para M1; auditoria de versões/transitivas/advisories permanece obrigatória antes de introduzir dependências. Sem merge, deploy ou publicação. 0/6 marcos aceitos, 0% ponderado até fechamento M0.


## Encerramento do M0 — 01/12/2026

**Marco de preparação concluído; 1/6 marcos aceitos (10% ponderado).** Aceite técnico da preparação, não homologação de produção ou autorização para merge. Base main preservada: b9d922b2dd7e238c5e975620e9af9ad83c9aeddf, Gradle 0.20.4 / 39. Nenhuma alteração no feed de produção, navegação, demais abas ou dependências.

### Evidência final

[PR #519](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/519), HEAD `c530853f6051de3fc16af35636ed2337d95bb9c0`, merge ref executada `596d2867143931d52331adc230b055a8b4bcd423`. [Execução #46548999816](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46548999816): quatro jobs concluídos com success (bots, interaction, profiles, Firestore integrado). Job bots #142307288542. [Artefato #15441787048](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46548999816/artifacts/15441787048), ZIP SHA-256 `3e934f969bea7c7086ead313c7e9f828080878536a63a593f91bc56d26db0c93`. Arquivos: qa-android-suite-results/feed-m0-cold/samples.json e summary.json. Conferidos por Python: 40 registros, 40 pares PID/início de processo distintos, 40 combinações de cenário/repetição, API 35, tempos positivos e montagem <= processo; cinco amostras por grupo e p50/p95 recomputados iguais aos resumos. p95 nearest-rank com cinco amostras é o máximo, não estimativa robusta de cauda.

| Modo | Relações | Processo até conteúdo p50/p95 (ms) | Montagem até conteúdo p50/p95 (ms) |
|---|---:|---:|---:|
| Recentes | 0 | 4932,7 / 5119,1 | 1399,3 / 1431,0 |
| Seguindo | 0 | 4903,3 / 5211,1 | 1250,9 / 1367,9 |
| Recentes | 1 | 6649,8 / 7755,2 | 3017,9 / 3388,7 |
| Seguindo | 1 | 5342,6 / 5531,8 | 1704,8 / 1839,9 |
| Recentes | 5 | 6868,6 / 7492,9 | 3373,2 / 3413,3 |
| Seguindo | 5 | 6108,3 / 6655,5 | 2299,3 / 2641,6 |
| Recentes | 20 | 10773,8 / 11980,2 | 7232,9 / 7586,0 |
| Seguindo | 20 | 8149,2 / 9127,0 | 4067,5 / 5067,3 |

Processo novo instrumentado em AVD QA Geral, inclui runner e login fictício; não representa abertura da MainActivity oficial nem cache de disco frio. Seguindo 0 mede estado vazio. Não comparar diretamente com remontagens.

Terceira série de remontagens no mesmo artefato: XML ThreeBotsOnlineEmulatorTest 3 testes, 0 falhas/erros/ignorados, feedM0BaselineIsolado 409,598 s. Logcat 102 registros, 40 amostras + 8 resumos + 3 resultados complementares únicos. p50/p95 Recentes 0/1/5/20: 330,7/1216,2; 967,9/1131,3; 551,0/1176,8; 2279,4/8657,8 ms. Seguindo: 346,1/409,9; 514,1/619,4; 747,2/786,5; 1585,2/3117,6 ms. Contagens de consultas de controle iguais às anteriores. detail-return, offline-reconnect, account-switch-denial e postAndMediaUnchanged novamente true. Total acumulado: 120 remontagens e 40 processos novos, 160 amostras. Variabilidade entre três execuções é relevante; usar mesmo protocolo e condições em comparações futuras, sem alegar ganho nesta etapa.

[Execução #46548999801, job de regras #142307278430](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46548999801/job/142307278430): log confirmou execução de feed-publications.test.mjs, mensagem de sucesso específica para amizade, revogação, imagem, comentários e canal, e código de saída 0. O arquivo também testa convidado, denúncia, remoção, acesso administrativo, escrita indevida, aviso vinculado a comentário e outras negações. Os casos de sessão da instrumentação comparam documentos de publicação e mídia antes/depois da negação. Não afirmar cobertura de todos os efeitos persistidos/eventos: testes adicionais de eventos, concorrência, idempotência e moderação end-to-end permanecem no gate de homologação M5 e nas regressões pertinentes. Não flexibilizar regras do servidor.

No HEAD de QA, 13 workflows concluídos success, dois skipped (prévia visual e QA navegação/publicação), nenhum em falha. Sem prova de publicação ou instalação em aparelho físico; os checks não equivalem à homologação geral. A falha de layout de cadastro anterior não se repetiu nas duas execuções seguintes, sem mudança daquele módulo; causa não isolada.

### Matriz final de aceite do marco de preparação

- [x] Inventário por componente e licenças principais fixadas; referências para M1 sem copiar código/assets.
- [x] Riscos e PRs concorrentes mapeados; preservar navegação e módulos compartilhados.
- [x] QA sintético executável comprovado em Android/Firestore locais.
- [x] Linha de base de consultas, latência quente/fria, frames e memória registrada; 160 amostras.
- [x] Rollback e limites de escopo documentados.
- [x] Decisão de não adicionar dependências ao M1: conjunto novo vazio; nenhuma licença transitiva nova para resolver agora. Auditoria de cada versão efetivamente escolhida permanece obrigatória antes de adoção futura (não declarar varredura de bibliotecas candidatas realizada).

**Resultado:** critérios originais de M0 na Issue #517 atendidos, preparação encerrada. O documento conserva histórico de pendências anteriores. Próximo marco M1 (20%) — modernização visual exclusivamente do feed, usando componentes próprios Compose/Material3, referências selecionadas, sem nova dependência, preservando callbacks e estados. Antes de editar, reconfirmar main/PRs concorrentes e usar branch isolada. Não executar merge ou publicar sem autorização específica. PRs #518 e #519 permanecem rascunhos para revisão. Nenhuma modificação de Skills; as evidências desta retomada confirmam procedimento existente de verificar artefatos além dos status CI.
