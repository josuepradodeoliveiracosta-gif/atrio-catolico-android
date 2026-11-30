# Átrio Feed 2.0 — M0: preparação e auditoria

Data: 30/11/2026. Issue [#517](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/issues/517).
**Estado: preparação documental executada; aceite do M0 bloqueado pela linha de base em execução e resolução de dependências. 0/6 marcos aceitos (0%).** Não iniciar mudanças funcionais antes de cumprir os critérios pendentes. Não é homologação nem autorização de produção.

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
