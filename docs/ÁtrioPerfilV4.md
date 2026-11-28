# ÁtrioPerfilV4

> Documento vivo de planejamento, auditoria, implementação e homologação do Perfil V4 do Átrio Católico. Atualizar este mesmo arquivo a cada avanço, com evidências e pendências explícitas. Não confundir planejamento, código integrado, testes, publicação e instalação.

**Última atualização:** 28/11/2026  
**Estado:** Marcos 1–3 concluídos e Marcos 2/3 integrados em d7c8ac7; CI pós-merge aprovado. Marco 4 em desenvolvimento e homologação na PR #490, draft.  
**Progresso ponderado estimado:** 43% (3 de 10 marcos encerrados)  
**Base auditada:** [main@9ad345a](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/9ad345aafda3504a5f2812213edc6622c8189e9c), versão integrada 0.20.4 / versionCode 39, conforme Gradle desse commit. Não representa a versão instalada.

## 1. Objetivo e limites

Aperfeiçoar o Perfil V3 com uma interface Android mais clara, acessível e coerente com a identidade católica, aproveitando seletivamente referências abertas sem reconstruir funções existentes.

Prioridade: segurança e correção; conclusão e prevenção de regressões; UX, acessibilidade e desempenho; simplicidade. Preservar dados, permissões, selos, conta, navegação e integrações existentes. Sem novos serviços pagos, dependências redundantes, alterações de produção, backup protegido, assinatura ou publicação sem aprovação específica. Trabalhar com dados fictícios em QA. Não criar recursos sem necessidade comprovada.

## 2. Resultado visual esperado

Proposta conceitual, não uma captura do aplicativo instalado: cabeçalho vinho e creme com detalhes dourados, avatar, nome e selos autorizados, edição de perfil e apresentação; seção de caminhada de fé com devoção/frase e interesses opt-in; discussão vinculada revalidada no toque; atalhos para publicações, salvos, Guardião e notificações; conta, privacidade e preferências; navegação inferior existente quando aplicável ao QA Geral. A capa litúrgica é uma proposta nova, não uma função comprovada; utilizar arte com procedência e licença verificadas. Preservar os controles de visibilidade, prévia pública e retirada de consentimento. Não inventar contadores, selos ou ações. Validar design contra a tela real e os tokens existentes antes de implementar.

## 3. Inventário do Marco 1

Arquivos identificados na árvore da base auditada, em `app/src/main/java/br/com/atriocatolico/`:

| Arquivo | Responsabilidade |
| --- | --- |
| ProfileScreen.kt | Perfil próprio, preferências, conta e administração |
| ProfileV3.kt | Editor, projeção, prévia e consentimento |
| PublicMemberProfile.kt | Perfil visitado, bloqueio, denúncia e discussões |
| ProfileV3InterestUi.kt / ProfileV3Interests.kt / ProfileV3DiscussionClient.kt | Interesses e discussão vinculada |
| ProfilePhotoUi.kt / ProfilePhotoStore.kt | Seletor, recorte e compressão de foto |
| RemoteProfileAvatar.kt / CloudinaryAvatarClient.kt | Cache e integração de avatar |
| ProfileDecoration.kt | Decoração existente |
| ProfileTimeline.kt / ProfileDiscussionHistory.kt | Linha do tempo, amizades e paginação |
| BadgeUi.kt / ClergyBadgeReviewScreen.kt | Selos e revisão |
| PerfilQaPilot.kt | Piloto restrito de perfil |

Código encontrado: edição de nome e apresentação; devoção e frase; faixa etária e estado civil opcionais; até três interesses selecionados; prévia pública; revogação de consentimento; discussões vinculadas; selos; recorte próprio e cache; histórico paginado; linha do tempo e amizades. Não se presume ativação remota.

Gradle: Compose Material3, Firebase Auth/Firestore/Messaging, WorkManager e testes Compose/JUnit. Não há dependência Coil, Image Cropper ou Compose Shimmer declarada no bloco de dependências consultado. O recorte existente limita entrada a 5 MB e saída JPEG a 180 KB; o cache de avatar existente usa LruCache de 12 MiB e HTTPS com host permitido. Verificar contratos completos antes de alterar.

## 4. Repositórios de referência e decisões preliminares

| Referência | Uso proposto |
| --- | --- |
| [Heron](https://github.com/tunjid/heron) | Padrões de interface social, sem importar o app |
| [Jetchat](https://github.com/android/compose-samples/tree/main/Jetchat) | Animações e transições Compose |
| [Now in Android](https://github.com/android/nowinandroid) | Estado, arquitetura e testes, sem modularização prematura |
| Tootsie | Referência de interface e privacidade; confirmar identidade exata, licença e qualidade antes de utilizar |
| [Coil](https://github.com/coil-kt/coil) | Adoção somente se demonstrar ganhos frente ao cache próprio, sem enfraquecer controles |
| [Android Image Cropper](https://github.com/CanHub/Android-Image-Cropper) | Dispensado inicialmente: recorte próprio já existe |
| [Compose Shimmer](https://github.com/valentinilk/compose-shimmer) | Preferir Compose nativo, se necessário |
| Instant | Dispensado inicialmente: Firebase já integrado; confirmar identidade exata antes de eventual consulta |

Nenhum código externo incorporado. MIT/Apache-2.0 são licenças candidatas permissivas; confirmar LICENSE, NOTICE, revisão exata, dependências, ativos e atribuições de cada trecho antes de importar. A triagem não é liberação jurídica integral.

## 5. Plano e progresso

`[█████████░░░░░░░░░░░] 43%` (barra ilustrativa; percentual ponderado é a referência).

| Marco | Peso | Progresso | Entrega e critério de aceite |
| --- | ---: | ---: | --- |
| 01. Auditoria e inventário | 10% | 100% | Base fixa, inventário, licenças, contratos de segurança e cobertura de testes revisados |
| 02. Arquitetura compartilhada | 10% | 100% | Reutilização de componentes sem ampliar indevidamente permissões do piloto |
| 03. Modernização visual | 15% | 100% | Design Compose acessível com todos os destinos existentes |
| 04. Editor de perfil | 10% | 80% | Preservar validações, consentimento, rascunhos, erros e troca de conta |
| 05. Fotografias e avatares | 10% | 0% | Preservar recorte, limites, remoção, moderação e controles de cache |
| 06. Identidade e participação católica | 10% | 0% | Selos, devoção, interesses, discussões, publicações e salvos sem dados fictícios na UI real |
| 07. Privacidade e segurança | 15% | 0% | Testes negativos de acesso, bloqueio, revogação e troca de UID |
| 08. Desempenho e acessibilidade | 5% | 0% | Medição frente à base, TalkBack, fonte ampliada e estados de carregamento |
| 09. Homologação Perfil QA | 10% | 0% | Testes do escopo permitido no piloto; casos completos em QA Geral local |
| 10. Integração e homologação QA Geral | 5% | 0% | CI e testes integrados com dados fictícios, revisão e aprovação separada |

O progresso é uma estimativa administrativa, não percentual de código entregue. Atualizar pesos apenas com justificativa; calcular soma de peso × fração concluída. Segurança é requisito transversal, não adiada ao marco 7.

### Marco 1 — checklist

- [x] Identificar commit e versão da base.
- [x] Inventariar componentes de perfil.
- [x] Mapear funções e dependências declaradas.
- [x] Triar referências externas e evitar dependências redundantes (licenças específicas pendentes antes de incorporar código).
- [x] Revisar contratos de segurança e cobertura existente; lacunas e critérios de regressão registrados na seção 6.1.

## 6. QA, segurança e custos

O Perfil QA existente é um piloto restrito, com e-mail verificado, edição própria de nome/apresentação e leitura de discussões próprias. Suas regras versionadas negam os demais recursos, inclusive campos privados V3, selos, fotos e chat. Não ampliar regras apenas para facilitar testes. Usar QA Geral local com Auth/Firestore Emulator para os fluxos completos V3/V4, mantendo ambientes, pacotes, credenciais e dados separados. Verificar estado real das regras remotas somente por consulta autorizada; nenhuma implantação é necessária para este marco.

Casos obrigatórios: titular versus visitante; publicação e ocultação atômicas; retirada de consentimento sem perda de dados legados; visitante offline/reconexão; troca de UID e respostas tardias; bloqueio e denúncia; selos sem elevação de privilégios; discussão indisponível/revalidação; recorte e limites de mídia; TalkBack e fonte a 150%; navegação e ausência de regressões. Não prometer revogação retroativa de cópias já obtidas por terceiros. Usar cache sensível somente conforme contrato e evidências de segurança.

Infraestrutura gratuita existente: Firebase Spark/emuladores, GitHub Actions conforme condições vigentes e componentes nativos. Cloudinary/Worker e custos precisam de verificação específica antes de eventual ativação. Nenhum novo billing.

### 6.1. Encerramento do Marco 1 — revisão estática de segurança (28/11/2026)

Main reconsultada: 9ad345aafda3504a5f2812213edc6622c8189e9c, sem mudança desde a base inicial. Revisados os contratos de [regras gerais](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/9ad345aafda3504a5f2812213edc6622c8189e9c/firestore.rules#L402-L655) e [dados privados V3](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/9ad345aafda3504a5f2812213edc6622c8189e9c/firestore.rules#L780-L890), além das [regras do piloto](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/9ad345aafda3504a5f2812213edc6622c8189e9c/firebase/qa-perfil/firestore.rules). Regras versionadas não equivalem a regras remotas publicadas.

| Contrato | Cobertura identificada |
| --- | --- |
| Titular, visitante, anônimo; projeção opt-in e campos permitidos | [public-profile.test.mjs](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/9ad345aafda3504a5f2812213edc6622c8189e9c/tests/security/public-profile.test.mjs), incluindo negação de enumeração, edição alheia e escrita direta de foto |
| Consentimento, ocultação e retirada atômica, preservação do legado e V2 | [profile-v3.test.mjs](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/9ad345aafda3504a5f2812213edc6622c8189e9c/tests/security/profile-v3.test.mjs); nega lotes parciais, campos residuais, exclusão indevida |
| Pergunta até 140 pontos de código; ID de discussão fora da projeção pública | [profile-v3-interests.test.mjs](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/9ad345aafda3504a5f2812213edc6622c8189e9c/tests/security/profile-v3-interests.test.mjs); Worker local, vínculo inexistente, remoção e projeções |
| Piloto owner-only, e-mail verificado, limite 20 e leitura própria | [qa-perfil-rules.test.mjs](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/9ad345aafda3504a5f2812213edc6622c8189e9c/tests/security/qa-perfil-rules.test.mjs); nega CRUD não permitido, selos, fotos, chats e escalada |
| Editor, falhas, descarte e respostas tardias | [ProfileEditorUiTest.kt](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/9ad345aafda3504a5f2812213edc6622c8189e9c/app/src/androidTest/java/br/com/atriocatolico/ProfileEditorUiTest.kt), [PerfilQaSaveEmulatorTest.kt](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/9ad345aafda3504a5f2812213edc6622c8189e9c/app/src/androidTest/java/br/com/atriocatolico/PerfilQaSaveEmulatorTest.kt) |
| Revogação entre sessões, foco, TalkBack, fonte ampliada, vínculo | [ProfileV3ConsentEmulatorUiTest.kt](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/9ad345aafda3504a5f2812213edc6622c8189e9c/app/src/androidTest/java/br/com/atriocatolico/ProfileV3ConsentEmulatorUiTest.kt), [ProfileV3DiscussionHttpEmulatorUiTest.kt](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/9ad345aafda3504a5f2812213edc6622c8189e9c/app/src/androidTest/java/br/com/atriocatolico/ProfileV3DiscussionHttpEmulatorUiTest.kt) |
| Navegação, mídia e isolamento de conta | [ProfileLayoutUiTest.kt](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/9ad345aafda3504a5f2812213edc6622c8189e9c/app/src/androidTest/java/br/com/atriocatolico/ProfileLayoutUiTest.kt), [ProfilePhotoUiTest.kt](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/9ad345aafda3504a5f2812213edc6622c8189e9c/app/src/androidTest/java/br/com/atriocatolico/ProfilePhotoUiTest.kt), [PublicMemberProfileUiTest.kt](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/9ad345aafda3504a5f2812213edc6622c8189e9c/app/src/androidTest/java/br/com/atriocatolico/PublicMemberProfileUiTest.kt) |

O [workflow focal](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/9ad345aafda3504a5f2812213edc6622c8189e9c/.github/workflows/qa-profile-v3-atomic.yml) prevê Auth/Firestore Emulator, Android API 35, Worker local e JVM qaGeral. A consulta de execuções por head_sha retornou sete runs concluídas com success: [relatório consolidado](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46184565927), [CodeQL](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46184256160), [segurança pública](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46184256127), [build](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46184256154), [versão](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46184256110), [OTA](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46184256098), [Guardião](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46184884218). Nenhum run focal V3 foi retornado para esse SHA nessa consulta. Não foram executados novos testes, nem inspecionados artefatos de compilação, nesta auditoria. Resultados anteriores não demonstram execução do V4.

**Achados e critérios obrigatórios de regressão (não são incidentes comprovados):**

- A01 / alta — [PublicMemberProfile.kt](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/9ad345aafda3504a5f2812213edc6622c8189e9c/app/src/main/java/br/com/atriocatolico/PublicMemberProfile.kt#L113-L135) recebe snapshots de cache sem exigir confirmação atual de servidor para info/viewerInfo; renderização de dados opcionais no cabeçalho e interesses merece política fail-closed quando acesso/atualidade não confirmados. [Teste offline](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/9ad345aafda3504a5f2812213edc6622c8189e9c/app/src/androidTest/java/br/com/atriocatolico/ProfileV3ConsentEmulatorUiTest.kt#L1025-L1135) registra campos em cache e na tela offline, mas só exige ausência após reconexão. V4 deve ocultar campos opcionais e afinidades em sessão sem confirmação suficiente, testar desconexão, revogação, reabertura e reconexão. Não prometer revogação de cópias externas ou detecção instantânea de revogação enquanto offline.
- A02 / alta — [estado de discussões](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/9ad345aafda3504a5f2812213edc6622c8189e9c/app/src/main/java/br/com/atriocatolico/PublicMemberProfile.kt#L100-L168) usa remember(uid) e efeito de paginação sem chave de sessão do visitante. Revisar retenção e callbacks após logout/troca de UID, descartar dados antigos e testar duas contas na mesma composição. Não afirmar vazamento sem teste.
- A03 / média — [cabeçalho e interesses](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/9ad345aafda3504a5f2812213edc6622c8189e9c/app/src/main/java/br/com/atriocatolico/PublicMemberProfile.kt#L170-L275) têm condições de visibilidade diferentes quanto a blocked e viewer. Definir contrato explícito de bloqueio (identidade mínima versus conteúdo) sem alterar silenciosamente política vigente; testar estados desconhecidos, bloqueio confirmado, desbloqueio e perda de rede.
- A04 / transversal — preservar direitos de selos e publicação de avatar, restrições do piloto, consentimento e projeções atômicas. Confirmar licenças de trechos/ativos antes de importar; não copiar aplicações inteiras.

**Portão de aceite do Marco 2:** propor reaproveitamento de componentes de apresentação puros, isolando estado e autorização por UID; manter Perfil QA restrito e QA Geral local para fluxos completos. Inventariar chamadas e consumidores antes de extrair componentes, evitar novos módulos/dependências por padrão, incluir regressões A01–A03 nos contratos de design e testes, não ampliar regras nem alterar produção. Aprovação dos testes específicos exigida antes de declarar implementação homologada.

Marco 1 encerrado no escopo documental/estático: cinco itens de inventário revisados, riscos e lacunas explícitos, nenhum código funcional modificado. Segurança dinâmica, testes completos e homologação continuam pendentes nos marcos correspondentes.

### 6.2. Marco 2 — primeira extração de arquitetura compartilhada (28/11/2026)

**Candidato:** [PR #488 (draft)](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/488), [commit b08bf25](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/b08bf25cbd76a1a0120a87b872a5e155ba0cadf9), branch `feature/atrio-perfil-v4-marco-02`, base 9ad345a. Diff confirmado com cinco arquivos, nenhum Gradle, regra, Worker ou configuração de produção alterado.

- [ProfileIdentityFields.kt](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/b08bf25cbd76a1a0120a87b872a5e155ba0cadf9/app/src/main/java/br/com/atriocatolico/ProfileIdentityFields.kt): componente Compose sem acesso ao Firebase, sem estado próprio e sem conhecimento de UID. Centraliza limites de entrada 35/180, mantendo variantes de rótulos, tags, contadores e número de linhas.
- Consumidores: `ProfileScreen.kt` (editor legado), `ProfileV3.kt` (editor unificado) e `PerfilQaPilot.kt` (piloto restrito). Autenticação, consentimento, salvamento, validação, estado e permissões continuam nos respectivos consumidores. Nenhuma dependência adicional.
- `ProfileEditorUiTest.kt`: novo cenário de rótulos, limites e estado desabilitado do componente no modo piloto. Testes existentes preservados. Nenhuma execução nova confirmada nesta intervenção.
- A01–A03 permanecem requisitos de segurança. Separar dados confirmados e cache, escopar estado/callbacks por sessão e estabelecer política de bloqueio; esta extração não resolve esses achados.

Checklist da extração inicial do Marco 2 (registro histórico: 80% estimado):
- [x] Mapear consumidores e limites de responsabilidade.
- [x] Definir componente de apresentação comum sem compartilhar autorização.
- [x] Adaptar os três consumidores e adicionar teste focal.
- [x] Verificar diff, preservar infraestrutura e abrir PR de revisão.
- [ ] Confirmar CI, testes Android dos três editores e piloto, revisão da arquitetura de visibilidade por sessão (A01–A03) e ausência de regressões; somente então encerrar o marco. Não considerar a PR integrada.

Consulta de Actions por SHA candidato: 13 execuções retornadas no momento do registro. [Prévia visual Átrio v2 — APK isolado](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46185711655): completed/skipped; [Piloto QA Geral Celular no Android Emulator](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46185711742): in_progress/pendente; [APK QA Geral Celular](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46185711606): completed/skipped; [QA Navegação e Publicação — emulador local](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46185711754): completed/skipped; [Resumo de escopo da Pull Request (somente leitura)](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46185711746): completed/success; [QA Android dos três bots (emulador isolado)](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46185711760): in_progress/pendente; [Validar selos (Android e Firestore)](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46185711608): in_progress/pendente; [QA Perfil V3 - projeção e consentimento](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46185711791): in_progress/pendente; [Segurança do repositório público](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46185711625): completed/success; [Conferir versão oficial do Átrio](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46185711670): completed/success; [Revisão de dependências vulneráveis em Pull Requests](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46185711676): in_progress/pendente; [Revisão automática - CodeQL (Kotlin, JS, Python e Actions)](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46185711656): in_progress/pendente; [Seguranca do repositorio - exclusoes em massa](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46185711684): completed/success Sem garantia de aprovação futura. Nenhum deploy, merge ou APK distribuído.

### 6.3. Marco 2 — isolamento de sessão e evidências de CI (28/11/2026)

A PR #488 continua em rascunho, sem merge. No candidato inicial b08bf25, 13 workflows retornados: 10 success e 3 skipped, nenhum failure. Confirmados os jobs android-consent e firestore-emulator do [QA Perfil V3](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46185711791), incluindo Android virtual/Worker local/JVM; [selos e regras](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46185711608), incluindo compilação, emuladores e gates de coexistência; [CodeQL](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46185711656) e [QA Geral Celular Emulator](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46185711742). Não foi inspecionado relatório individual de cada teste da extração.

**Retificação A01:** leitura integral de PublicMemberProfile.kt na base demonstra que toPublicMemberInfo já filtra campos opcionais V3, interesses, perguntas e revision quando snapshot vem de cache ou tem escrita pendente. Nome, bio e data da apresentação anterior podem permanecer em cache. O achado original superestimava a exposição dos campos opcionais; a lacuna de assert explícito no teste offline permanecia. Não há incidente de vazamento comprovado.

**Novo candidato:** [645f32e](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/645f32ef2af3514f8da675fbb474cba8a27591e9), na mesma [PR #488](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/488), dois arquivos adicionais (PublicMemberProfile.kt e ProfileV3ConsentEmulatorUiTest.kt).

- A02: paginação, cursor, estados de loading/falha e ações passam a ser escopados por banco, sessão/UID e perfil alvo; paginação reinicia ao mudar bloqueio ou estado do fórum. Consulta usa Source.SERVER, exige visitante válido e descarta callbacks de sessão antiga. Sem sessão válida, não renderiza lista, contagem ou controles de denúncia. Listeners de apresentação exigem sessão e descartam erros/respostas antigas. Não altera regras ou autorização remota.
- A01: reforço do teste offline para exigir que a devoção desapareça e os campos opcionais não sejam exibidos após perda da confirmação do servidor. Novo cenário de lista de discussões quando o UID da tela deixa de corresponder à sessão, seguido de recuperação. São testes adicionados, não aprovados ainda.
- A03: manter identidade mínima e controles de bloqueio/denúncia da política existente; não redefinir silenciosamente visibilidade do cabeçalho ou tratar bloqueio como ACL do servidor. Interesses e discussões permanecem sujeitos ao bloqueio. Política de estado desconhecido, cabeçalho e perda de rede ainda precisa de validação específica no Marco 7; não declarar este achado corrigido.

Consulta de Actions pelo novo SHA: 14 execuções retornadas. [Validar selos (Android e Firestore)](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46186964554): in_progress/pendente; [Prévia visual Átrio v2 — APK isolado](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46186964427): completed/skipped; [APK QA Geral Celular](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46186964472): completed/skipped; [QA Navegação e Publicação — emulador local](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46186964420): completed/skipped; [Revisão automática - CodeQL (Kotlin, JS, Python e Actions)](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46186964400): in_progress/pendente; [Piloto QA Geral Celular no Android Emulator](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46186964379): in_progress/pendente; [QA Android dos três bots (emulador isolado)](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46186964579): in_progress/pendente; [Segurança do repositório público](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46186964551): completed/success; [Resumo de escopo da Pull Request (somente leitura)](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46186964415): completed/success; [QA Perfil V3 - projeção e consentimento](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46186964413): in_progress/pendente; [Conferir versão oficial do Átrio](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46186964430): completed/success; [Chat 3 — Item 13 workflow UI sobre](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46186964538): completed/failure; [Revisão de dependências vulneráveis em Pull Requests](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46186964436): in_progress/pendente; [Seguranca do repositorio - exclusoes em massa](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46186961770): completed/success Resultados do SHA anterior não homologam o novo commit. Aguardam-se testes focais e revisão do diff para concluir Marco 2. Progresso administrativo estimado 90% do marco / 19% geral, não percentual de código pronto.

### 6.4. Marco 2 — compatibilidade com auditoria de moderação (28/11/2026)

O workflow [Chat 3 — Item 13](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46186964538) do candidato 645f32e falhou no gate de preservação de blobs antes da compilação. A análise do log do job 141108915637 confirmou a lista de arquivos fixados. A base exigida 58eed18 é ancestral do candidato; o teste ProfileV3ConsentEmulatorUiTest.kt no SOURCE_SHA 6975e9d e no candidato b08bf25 tem blob 76010ef72767a569a3e745b0779686d7d44ae17a, enquanto 645f32e alterava esse blob. Não remover, afrouxar ou ignorar a verificação.

**Correção de escopo:** [commit c2b6648](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/c2b66486fc4361e34e0de514133fdacba53f780b), mesma PR #488. Restaurado integralmente o arquivo auditado (blob idêntico confirmado pela leitura remota); adicionada suíte independente [ProfileV3SessionEmulatorUiTest.kt](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/c2b66486fc4361e34e0de514133fdacba53f780b/app/src/androidTest/java/br/com/atriocatolico/ProfileV3SessionEmulatorUiTest.kt), com dois testes sintéticos de sessão e perda de confirmação offline; acrescentada uma chamada no runner focal V3 existente, sem alterar o workflow protegido. Diff acumulado confirmado com oito arquivos e ausência do teste protegido na lista de alterações. A suíte original permanece intacta. Nenhum dado real ou serviço remoto acessado.

Consulta de Actions do novo SHA: 16 execuções retornadas. [APK QA Geral Celular](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46187088291): completed/skipped; [Revisão automática - CodeQL (Kotlin, JS, Python e Actions)](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46187088350): pending/pendente; [QA Navegação e Publicação — emulador local](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46187088341): completed/skipped; [Segurança do repositório público](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46187088384): in_progress/pendente; [Prévia visual Átrio v2 — APK isolado](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46187088278): completed/skipped; [Validar selos (Android e Firestore)](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46187088420): pending/pendente; [QA Android dos três bots (emulador isolado)](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46187088392): pending/pendente; [Resumo de escopo da Pull Request (somente leitura)](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46187088183): completed/success; [Avisos de Conversas no Android Emulator](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46187088249): in_progress/pendente; [Item 15 — compatibilidade com main, restauração 18+ e avisos no Android Emulator](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46187088272): in_progress/pendente; [QA Perfil V3 - projeção e consentimento](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46187088247): in_progress/pendente; [Guardião V2 — telas Android no emulador (somente novos cenários)](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46187088370): in_progress/pendente; [Conferir versão oficial do Átrio](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46187088197): completed/success; [Piloto QA Geral Celular no Android Emulator](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46187088438): in_progress/pendente; [Revisão de dependências vulneráveis em Pull Requests](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46187088232): in_progress/pendente; [Seguranca do repositorio - exclusoes em massa](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46187086682): completed/success A restauração do blob é comprovada, mas a aprovação do gate e dos testes novos exige execução no SHA c2b6648. Progresso permanece 90% do Marco 2 / 19% geral. Sem merge ou deploy.

### 6.5. Marco 2 — homologação focal comprovada e ajuste da partição de testes (28/11/2026)

Na revisão c2b6648, 16 workflows retornados: 12 success, 3 skipped e 1 failure. [QA Perfil V3](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46187088247) aprovado em ambos os jobs (Firestore e Android/JVM); log do job 141109305066 confirma explicitamente "QA Android: ProfileV3SessionEmulatorUiTest aprovada". Também aprovados [selos/regras](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46187088420), [CodeQL](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46187088350), [Guardião V2](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46187088370) e [QA Geral Celular](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46187088438). O workflow de Item 13 que falhou na revisão anterior não foi retornado para c2b6648; não afirmar aprovação desse gate. Blob protegido permanece idêntico (76010ef72767a569a3e745b0779686d7d44ae17a).

A falha restante em [QA Android dos três bots](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46187088392) ocorreu no pré-teste offline "Validar plano de grupos offline" nos três grupos, antes da execução Android. Log do job 141109379908: test_complete_disjoint_partition e test_focal_suites_stay_on_their_selected_routes falharam por ausência da nova suíte na lista esperada. O job de Firestore passou. Não há evidência de falha funcional dos bots nesse run.

**Correção:** [commit a0fed62](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/a0fed625ada49f0bf8cbd6f2fc59cd178e0a943f), PR #488, alteração de uma linha em scripts/test_qa_android_groups.py: registrar ProfileV3SessionEmulatorUiTest na rota focal V3. Nenhuma asserção removida, nenhum gate desabilitado, nenhum código Android alterado nesse commit. Conferência estática independente por leitura remota: 32 chamadas/32 esperadas, sem duplicatas, partição da matriz e quatro rotas focais corretas. Isso não substitui a execução do teste Python no CI. O hash do teste protegido foi novamente conferido.

**Contrato A03:** revisão de PublicMemberProfile.kt confirma que lista, contagem, paginação, afinidades, interesses, conversas, timeline e canal dependem de visitante válido e ausência de bloqueio; modo gerenciado trata estado não confirmado como bloqueado. Cabeçalho (nome, avatar, selos, apresentação e campos voluntários confirmados) tem política distinta; não ampliar nem alterar silenciosamente o comportamento. Controles de denúncia e desbloqueio permanecem acessíveis ao visitante autenticado. Validar no Marco 7 o contrato de cabeçalho, comportamento de bloqueio legado, estado desconhecido, revogação e perda de rede. Bloqueio de interface não equivale à ACL de servidor. A revisão arquitetônica está registrada, mas o requisito de privacidade funcional A03 continua aberto.

Consulta do novo SHA: 16 workflows retornados, 5 success, 0 failure, 3 skipped e 8 pendentes/em execução. [QA focal V3](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46188127172), [QA Android dos três bots](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46188127055). A aprovação anterior não substitui o CI do novo SHA. Marco 2 estimado 95%, geral 19,5%; pendência final de homologação. Main preservada no SHA 9ad345a na consulta; PR draft, sem merge, deploy ou distribuição.

### 6.6. Marco 2 — reexecução seletiva do CI (28/11/2026)

Candidato a0fed62, PR #488: 16 workflows retornados, 11 success, 3 skipped, 2 failure. Partição offline aprovada nos três grupos de QA Android. [QA focal V3](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46188127172) aprovado, com log do job 141112537663 confirmando a suíte ProfileV3SessionEmulatorUiTest. Editor e salvamento Perfil QA passaram no grupo profiles; Firestore, CodeQL, Guardião V2 e QA Geral Celular também aprovados.

Pendências diagnosticadas:
- [QA Android dos três bots](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46188127055), job profiles 141112537171: ProfileLayoutUiTest.registrationWelcomeKeepsActionsReachableOnCompactScreenWithLargeText falhou na comparação de limites geométricos da ação de boas-vindas. Os grupos interaction e bots, e o job Firestore, passaram. Não alterar a asserção ou o layout de cadastro sem confirmar a causa.
- [Item 15](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46188127118), job age18 141112817201: processQaGeralAndroidTestManifest falhou antes dos testes Android; etapa de inspeção do APK falhou por inexistência do artefato. Contrato Firebase e job lucia passaram. Causa raiz do manifesto ainda não confirmada pelo log disponível.

Reexecução somente dos jobs falhos de ambos os runs solicitada pelo GitHub e aceita. Sem novo commit de código, sem alteração em workflows ou controles de segurança. Não classificar as falhas como instabilidade confirmada antes da reexecução; se persistirem, diagnosticar em escopo separado e preservar asserções. Marco 2 permanece em 95%, total 19,5%, sem merge ou início do Marco 3. Main na consulta: 9ad345a.

### 6.7. Marco 2 — resultado da segunda tentativa e preparação do próximo escopo (28/11/2026)

- [Item 15 / tentativa 2](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46188127118/attempts/2): success, todos os três jobs aprovados. Job age18 141116808468 confirmou os testes de avisos/sessão/revogação e manifesto/pacote/SHA-256 do APK. A falha anterior não se reproduziu; causa raiz não comprovada.
- [QA Android / tentativa 2](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46188127055/attempts/2): in_progress/pendente. Última leitura de jobs: bots, interaction e Firestore aprovados; profiles 141116799429 em execução, partição offline aprovada. Não dispensar a falha geométrica anterior até confirmação do grupo profiles.
- Estado consolidado do candidato a0fed62: 12 success, 3 skipped, 1 in_progress. Main permanece 9ad345a e PR #488 sem merge na consulta inicial. Sem alteração de código neste acompanhamento. Marco 2 permanece 95%, 19,5% geral.

**Preparação documental para Marco 3 (não constitui implementação):** leitura do [ProfileScreen.kt](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/a0fed625ada49f0bf8cbd6f2fc59cd178e0a943f/app/src/main/java/br/com/atriocatolico/ProfileScreen.kt), [ProfileDecoration.kt](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/a0fed625ada49f0bf8cbd6f2fc59cd178e0a943f/app/src/main/java/br/com/atriocatolico/ProfileDecoration.kt) e [ProfileV3.kt](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/a0fed625ada49f0bf8cbd6f2fc59cd178e0a943f/app/src/main/java/br/com/atriocatolico/ProfileV3.kt). O perfil completo já contém cabeçalho com avatar, selos, insígnia, bio, editor unificado e prévia pública; resumo V3, timeline/canal condicionais, participação, publicação, preferências, notificações, apoio e conta. O ornamento existente é vetorial local, sem rede. Ordem de implementação proposta após o aceite do Marco 2: (1) aprimorar visualmente o cabeçalho próprio, reutilizando tokens/ornamento existentes e ações reais; (2) organizar participação e navegação sem remover destinos ou mudar flags; (3) validar modo escuro, fonte 150%, tela compacta, TalkBack e contraste; (4) comparar capturas do QA isolado. Não criar novos recursos de backend, contadores fictícios, bibliotecas ou assets externos. Não adicionar acesso comunitário ao piloto. Não confundir o mockup com captura real. A capa litúrgica depende de validação do mecanismo existente e escopo, não introduzir dependência de rede.

### 6.8. Encerramento do Marco 2 (28/11/2026)

Candidato a0fed625ada49f0bf8cbd6f2fc59cd178e0a943f da PR #488: consulta de Actions retornou 16 workflows concluídos, 13 success, 3 skipped e zero falhas. [QA Android tentativa 2](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46188127055/attempts/2) aprovado nos quatro jobs; log de profiles 141116799429 confirma ProfileLayoutUiTest, ProfilePhotoUiTest, ProfileEditorUiTest, PerfilQaSaveEmulatorTest e saída status=0. [Item 15 tentativa 2](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46188127118/attempts/2) aprovado. [QA V3](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46188127172) aprovado, com nova suíte de sessão. Falhas anteriores não se reproduziram; causa raiz não comprovada. Gate específico do Item 13 não retornou no SHA final, e o blob protegido permaneceu intacto conforme conferência anterior.

Aceite: componente comum e três consumidores; limites e comportamento preservados; regressões focais e grupos aprovados; isolamento de sessão e partição de testes verificados. Contrato A03 de bloqueio permanece requisito funcional do Marco 7. Marco 2 concluído para candidato QA (100%); geral 20%. Não representa integração, publicação ou instalação. Main continua 9ad345a; PR #488 em rascunho, sem merge.

### 6.9. Marco 3 — primeira alteração visual (28/11/2026)

[PR #489](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/489), draft empilhada sobre feature/atrio-perfil-v4-marco-02 (a0fed62 homologado), [commit 3df50e7](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/3df50e7e4eb57dc03b6e6fe0467e348cfd226fb4). Decisão: branch separada para preservar escopo e evidências da PR #488, sem merge nem alteração da main. Retarget/revalidação após integração autorizada do Marco 2. Diff de três arquivos confirmado.

- ProfileDecoration.kt: ProfileIdentityCover, ornamento vetorial de arcos de vitral e cruz, 76dp, tokens Wine/WineSoft/Gold, sem imagem externa, rede ou estado de conta. Capa fixa, ainda não litúrgica.
- ProfileScreen.kt: capa no cartão de identidade próprio; tipografia e cores semânticas de nome e bio; avatar, selos, insígnia, editor, prévia, resumo, ações e flags mantidos. Piloto Perfil QA e perfil público não alterados neste commit.
- ProfileLayoutUiTest.kt: acrescenta asserções de capa, avatar e nome ao cenário existente de fonte ampliada. Não remove asserções ou gates.
- Consulta de Actions: 0 workflows retornados. Nenhum resultado de execução ainda. O workflow amplo android-bots-ui tem filtro de base main/qa específico; PR empilhada pode não disparar esse CI. Não declarar teste visual aprovado nem capturas reais sem execução; exigir CI e evidência do QA isolado antes de encerrar.

Progresso estimado: 20% do Marco 3 (primeiro de cinco entregáveis: estrutura inicial do cabeçalho); peso 15%, acrescenta 3 pontos ao geral, total 23%. Pendências: organização de participação, evolução visual coerente dos cartões, modo escuro/TalkBack/tela compacta e captura/comparação real. A03 permanece no Marco 7. Nenhuma dependência, regra, Firebase ou produção alterada.

### 6.10. Marco 3 — cartões de participação (28/11/2026)

[PR #489](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/489), [commit c9e8adf](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/c9e8adf7f73e3e340797e66e267a66376d9b3c7e), base empilhada a0fed62. Diff deste commit confirmado: dois arquivos existentes, ProfileScreen.kt e ProfileLayoutUiTest.kt.

- Agrupamento visual "Conversas e atividades" e "Contribuição e revisões"; mantém os cinco destinos originais, rótulo Chat/Conversas condicionado à flag existente e descrição da sincronização de discussões acompanhadas. Não mostra grupo vazio quando fórum desativado e chat indisponível. Sem contadores fictícios ou novos destinos.
- ProfileAction com altura mínima 64dp, ícone decorativo de 40dp, títulos em negrito e cores semânticas onSurface/onSurfaceVariant, tags estáveis e cabeçalhos de grupo com semântica heading. Texto não truncado. Ações e estado continuam pertencendo ao consumidor, nenhuma mudança de backend.
- Cenário de fonte ampliada verifica ação de histórico e revisão com tags/click action; novo cenário verifica ausência de chat/fórum quando indisponíveis e callback de chat quando habilitado. Testes implementados, não executados.
- Consulta do SHA c9e8adf retornou zero workflows; a consulta de 3df50e7 também não retornou runs. PR empilhada não possui evidência de CI até aqui; android-bots-ui é restrito à base main e uma base QA específica. A conexão atual não oferece disparo manual de workflow. Não enfraquecer filtros de CI nem criar workflow redundante; obter execução isolada autorizada ou retarget após integração autorizada da PR #488. Sem homologação ou capturas novas.

Marco 3: 40% estimado (dois de cinco entregáveis implementados: cabeçalho e organização da participação); geral 26%. Restam evolução dos demais cartões, validação em modo escuro/tela compacta/TalkBack e captura/comparação real. Main 9ad345a, PR #488 permanece preservada e PR #489 draft. Nenhum merge, deploy, Firebase, dependência ou produção alterada.

### 6.11. Marco 3 — coerência dos cartões restantes (28/11/2026)

[PR #489](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/489), [commit 8ce84a3](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/8ce84a30b46bc0e357413c3c09287e6507a36e29), base a0fed62. Diff deste commit confirmado em dois arquivos existentes (ProfileScreen.kt e ProfileLayoutUiTest.kt); main preservada em 9ad345a.

- Reutilização de ProfileCard e ProfileActionIcon, privados no arquivo de tela, para padronizar superfície, borda, raio e ornamento de ícones. Cartão de apresentação pública encapsula o componente original sem alterar publicação/consentimento; selos reutiliza a ação existente com a mesma tag e destino. Conta e privacidade com alvo de toque mínimo 64dp e cor semântica, mantendo expansão e ações sensíveis. Ajuda e suporte com espaçamento e cores semânticas e texto flexível no botão de expansão.
- Preferências, notificações, apoio, timeline e canal mantêm os componentes próprios para evitar encapsulamento redundante ou alteração de responsabilidades. Nenhum fluxo remoto, permissão, flag, dependência, arquivo novo, workflow ou piloto alterado.
- Teste existente reforçado com acesso ao cartão de apresentação pública e ações de conta/selos. Asserções de regressão anteriores preservadas em seu objetivo; clique de selos e conta usa assertHasClickAction. Revisão estática do diff realizada, ainda sem compilação nem teste de execução.
- Consulta de Actions do SHA 8ce84a3 retornou zero workflows. A PR #489 é empilhada; CI amplo limitado por base. Não retarget, merge ou alterar filtros automaticamente; execução manual do workflow existente em branch candidata, ou integração autorizada da PR #488 seguida de retarget e CI, são opções para obter evidências. Não afirmar homologação visual ou contraste sem teste.

Progresso administrativo estimado: 60% do Marco 3 (3 de 5 entregáveis implementados: cabeçalho, participação e demais cartões próprios), total 29%. Restam acessibilidade/tema (modo escuro, fonte ampliada, tela compacta e TalkBack) e evidências de execução/capturas. A03 segue no Marco 7. Nenhum merge, publicação ou distribuição.

### 6.12. Marco 3 — desenvolvimento local, contraste e tela compacta (28/11/2026)

[PR #489](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/489), [commit 1a2410b](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/1a2410b8a659dc226cce2f833eb153c3c16eb326), base a0fed62. Diff confirmado: três arquivos existentes (ProfileScreen.kt, ProfileLayoutUiTest.kt e LiturgicalPaletteTest.kt). Main preservada em 9ad345a.

- Metodologia solicitada: desenvolver e validar localmente o máximo possível, consolidar alterações e deixar compilação Android e testes instrumentados para GitHub Actions. Ambiente local contém Git, Java, Kotlin, Python e Node; não dispõe de Android SDK/ADB/Gradle/emulador. A tentativa de leitura Git direta falhou por DNS; leitura remota realizada pelo conector. Não foi obtido checkout completo local.
- Auditoria Python local, com valores das paletas de LiturgicalTheme.kt transcritos da base 8ce84a3: 7 paletas x 2 modos (claro/escuro), 6 pares de contraste por combinação, 84/84 verificações aprovadas. Mínimos: títulos de seções 6,32:1; títulos de cartões 14,00:1; texto secundário 7,25:1; ícone/contêiner 5,85:1; bordas 4,99:1; seta 7,25:1. Auditoria numérica dos pares opacos, não de pixels renderizados, ornamentos ou de todos os componentes do app. 7 verificações estruturais dos trechos preparados localmente também passaram; não equivalem a compilação ou execução Android.
- ProfileSectionTitle: título ocupa largura flexível e pode quebrar linha; divisor decorativo movido abaixo do título, semântica heading aplicada ao texto. Nenhuma mudança de destino, autorização ou lógica.
- ProfileLayoutUiTest: novo cenário isolado, paleta escura, dimensão 320 x 420 dp, fonte 150%, sem fórum, com verificação do título semântico, áreas de toque de 48dp e ações de revisões, conta e ajuda.
- LiturgicalPaletteTest: amplia cobertura de contraste para as paletas, modos e flag red, incluindo cores de títulos, texto, ícones e bordas. Os testes Kotlin/Compose foram escritos, mas ainda não executados.
- Consulta de Actions para 1a2410b: zero workflows. A PR empilhada continua fora da base prevista pelos filtros; não há disparo manual disponível no conector. Não alterar gates, retarget, integrar ou publicar automaticamente. A validação restante exige execução do CI existente, por disparo manual na branch candidata ou após integração autorizada do Marco 2 e ajuste da base da PR #489.

Progresso administrativo estimado: 80% do Marco 3 (quarto entregável implementado, validação numérica local concluída; testes Android, TalkBack real e capturas continuam pendentes), total 32%. Nenhum arquivo novo no repositório, dependência, Firebase, workflow ou produção alterado. Não confundir a implementação dos testes com sua aprovação.

### 6.13. Marco 3 — preparação de evidências e acionamento do CI (28/11/2026)

[Commit 104f648](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/104f64890a522745360f54920115efa0cc112288) da PR #489: duas capturas adicionais no cenário de tela compacta escura de ProfileLayoutUiTest.kt, usando o mecanismo de captura preexistente (07-perfil-compacto-escuro.png e 08-participacao-compacta-escura.png). O runner já coleta /data/local/tmp/atrio-profile-preview para qa-android-suite-results/profile-preview, artefato qa-bots-android-ui-reports-profiles. Não alterar runner, workflows, permissões, funções do aplicativo ou dependências.

Validação local real nesta etapa: Python reexecutou 84/84 verificações de contraste; parser PSI do compilador Kotlin local analisou sintaticamente os três trechos (teste compacto, teste de paleta, título de seção encapsulado em função) sem erros após ajustar o invólucro do parser. Não é compilação com dependências Android/Compose nem execução dos testes instrumentados. Sem SDK/Gradle/ADB/emulador e DNS para GitHub indisponível.

CI: consulta do SHA 104f64890a522745360f54920115efa0cc112288 retornou 0 workflows. Os workflows existentes aceitam workflow_dispatch e utilizam projeto demo-atrio-v11 isolado. O conector não fornece dispatch; permite reexecutar runs existentes, mas não há run do candidato. Preservar base empilhada e não criar novos workflows/PRs ou retarget sem autorização. Ação manual mínima pelo titular: abrir [QA Android dos três bots](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/workflows/android-bots-ui.yml) e [QA Perfil V3](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/workflows/qa-profile-v3-atomic.yml), selecionar a branch feature/atrio-perfil-v4-marco-03 e Run workflow. O segundo inclui JVM (paleta) e testes focais de TalkBack V3, não equivale a prova de fala dos novos cartões; inspecionar evidência específica quando disponível. Confirmar head_sha, artefatos e relatórios, não declarar capturas produzidas antes da execução.

Marco 3 permanece 80%, geral 32%, até homologação efetiva. Main 9ad345aafda3504a5f2812213edc6622c8189e9c; PR #488 preservada, PR #489 draft. Sem merge/deploy/publicação.

### 6.14. Marco 3 — CI automático retomado (28/11/2026)

Referência: [Prompt — Fluxo de desenvolvimento](https://drive.google.com/file/d/1mNqSnkmv1XG4Bvn8Xn8LGqjFkGYanxpC/view), reaberto localmente. Reexecução local real: Python 84/84 verificações de contraste e parser Kotlin PSI sem erros em três trechos (compacto com capturas, paleta, título). Sem checkout completo, SDK, Gradle ou acesso DNS ao GitHub; não equivale a compilação Android.

Após solicitação de retomada segundo o prompt, [PR #489](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/489) teve base temporariamente alterada para main (9ad345a), foi fechada e reaberta mantendo draft e head 104f64890a522745360f54920115efa0cc112288; nenhum commit funcional novo. Retarget sozinho não acionou CI; evento reopened acionou os workflows existentes. Comparação cumulativa com main: nove commits, 12 arquivos, zero mudanças de workflow, configuração Firebase ou dependências; inclui o candidato Marco 2 já homologado da PR #488. PR #488 permanece aberta/draft no mesmo SHA a0fed62. Não integrar duas PRs sobrepostas: rever base, escopo e dependência antes de qualquer merge autorizado.

Consulta do candidato retornou 18 execuções (incluindo eventos duplicados de proteção do repositório): quatro success, três skipped, onze in_progress. Confirmados [QA Android dos três bots](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46194563004) e [QA Perfil V3](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46194563131), ambos em execução no SHA 104f64890a522745360f54920115efa0cc112288. Não há aceite da compilação, testes instrumentados ou capturas até o resultado. Marco 3 permanece 80%, geral 32%. Main intacta; nenhuma publicação, deploy, integração ou alteração de permissões.

### 6.15. Marco 3 — evidências reais e regressão de cadastro (28/11/2026)

Candidato 104f64890a522745360f54920115efa0cc112288, PR #489 draft. Primeira rodada de 18 execuções: 14 success (inclui três execuções de proteção), 3 skipped, 1 failure. QA Android [46194563004](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46194563004): Firestore, bots e interaction aprovados; profiles (job 141132726135) reprovado exclusivamente em EmailVerificationAndroidUiTest. Compilação e suítes ProfileLayoutUiTest (16/16), ProfilePhotoUiTest (3/3), ProfileEditorUiTest (5/5), DesignV2UiTest (9/9), PerfilQaSaveEmulatorTest (5/5) aprovadas. XML de ProfileLayoutUiTest confirma os novos cenários de tela compacta escura e flags de participação.

Análise local dos ZIPs de artefatos 15283581284 e 15283706385: LiturgicalPaletteTest 2/2; ProfileV3PolicyTest 5/5; ProfileV3ConsentEmulatorUiTest 17/17, ProfileV3SessionEmulatorUiTest 2/2, ProfileV3DiscussionHttpEmulatorUiTest 1/1. Log TalkBack registra fala real de "Informações atualizadas." e evento Android tipo 2048 com fonte 150%; evidência do editor, não da fala individual de todos os novos cartões. Inspeção das capturas 01-identidade-fonte-ampliada, 07-perfil-compacto-escuro e 08-participacao-compacta-escura confirma cabeçalho vetorial, tema litúrgico verde/roxo conforme paleta, contraste visual e quebra de linha. Capturas compactas mostram viewport de teste 320x420dp, não a tela completa de uso real. Área branca fora do viewport é a moldura do teste; as capturas são evidência de estados parciais roláveis, não de ausência absoluta de cortes em toda a interface.

Falha: tresOpcoesDeParticipacaoAbremOCadastroEVoltamParaAEscolha, ComposeTimeoutException 45000ms na linha 149 (waitForTag("atrio-auth-email") após ação de login). XML preservado. Blob do teste a921367c1fdeed054f4e6bbd80255d2b54e6c785 igual ao candidato do Marco 2; diff entre a0fed62 e 104f648 limitado a quatro arquivos (ProfileLayoutUiTest, ProfileScreen, ProfileDecoration e LiturgicalPaletteTest). Não há causa raiz comprovada nem evidência suficiente para modificar cadastro ou ampliar timeout. Reexecução única somente do job profiles solicitada com sucesso, sem novos commits ou alteração de código. Se repetir, investigar fluxo de autenticação e causa antes de corrigir. Consulta imediata: tentativa 2, status in_progress.

Marco 3 estimado em 95%, geral 34,25%: evidência visual, contraste e testes próprios aprovados, falta confirmar regressão de cadastro no CI cumulativo. Main 9ad345aafda3504a5f2812213edc6622c8189e9c, PR #488 preservada e PR #489 draft, sem integração, publicação ou Firebase remoto.

### 6.16. Marco 3 — regressão reproduzida, ajuste focal do teste (28/11/2026)

Tentativa 2 de [QA Android 46194563004](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46194563004/attempts/2), job profiles 141140348806, reproduziu exclusivamente a falha de cadastro. Todas as suítes próprias do perfil novamente aprovadas. Artefato 15284079397 analisado localmente com Python: EmailVerificationAndroidUiTest 6 testes, 1 falha, zero erros/skips; stack trace confirma waitForTag, linha 118, chamado na linha 149 após clique em login. Não insistir em reruns sem correção.

Diagnóstico estático: OnlineAuthScreen navega WELCOME -> PARTICIPATION -> REGISTER e volta; callback onLogin atribui LOGIN. WelcomeVitralEntry usa fallback enquanto rememberWelcomeVitralFrame decodifica em Dispatchers.IO, depois substitui a árvore da tela; o teste de navegação pode clicar durante essa transição. Hipótese de corrida de composição, não causa raiz comprovada. WelcomeVitralUiTest.realWelcomeNavigatesToLoginAndRegistrationInAllSixSeasons já espera a tag do vitral antes das ações, com calendário determinístico.

Correção focal preparada localmente: data fixa 2026-11-28 (Tempo Comum), espera pela tag do vitral esperado antes de criar conta e entrar, waitForIdle e asserções de visibilidade/habilitação. Preservados os três caminhos de participação, retorno, tag de e-mail, título de login, ausência do nome e timeouts originais. Sete verificações locais de preservação e parser Kotlin PSI aprovados. Sem SDK/Gradle, não foi possível executar Android localmente. [Commit e621427](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/e621427a593a5b14effa922ec8cc0cdad3166a84) modifica exclusivamente EmailVerificationAndroidUiTest.kt (22 adições, 7 remoções); sem alterar código de produção, regras ou workflows. Decisão de incorporar a correção de teste à PR #489 para desbloquear a homologação cumulativa, sem criar PR/branch adicional. CI automático será conferido no novo SHA; não transferir aceite do SHA anterior.

Progresso administrativo mantido em 95% do Marco 3 e 34,25% geral; testes novos ainda pendentes. Main preservada em 9ad345a, PR #489 draft e PR #488 não integrada. Nenhum merge, publicação ou deploy.

### 6.17. Encerramento do Marco 3 — candidato homologado (28/11/2026)

[PR #489](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/489), candidato e621427a593a5b14effa922ec8cc0cdad3166a84. Consulta de Actions: 16 execuções concluídas, 13 success, 3 skipped, zero falhas. [QA Android dos três bots](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46198507049) aprovado nos quatro jobs: interaction 141145093302, Firestore 141145093474, profiles 141145093475, bots 141145093531. Log do job profiles confirma ProfileLayoutUiTest, ProfilePhotoUiTest, ProfileEditorUiTest, DesignV2UiTest, EmailVerificationAndroidUiTest e PerfilQaSaveEmulatorTest aprovadas e status=0. A falha repetida no candidato anterior não se reproduziu após sincronizar a espera pelo vitral. O resultado sustenta a hipótese, sem comprovar causalidade exclusiva. [QA Perfil V3](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46198507159) aprovado nos jobs Android e Firestore.

Evidência visual do SHA 104f648 permanece aplicável ao código visual idêntico: comparação 104f648...e621427 confirma exclusivamente alteração de EmailVerificationAndroidUiTest.kt. As capturas reais e limites da avaliação de TalkBack estão registrados na seção 6.15. Artefato do candidato final para profiles: 15285630033. Não confundir teste do editor com comprovação individual de leitura de todos os cartões. Sem afirmação de homologação em dispositivo físico ou ambiente Firebase remoto.

Marco 3 concluído para QA isolado (100%); progresso ponderado 35%, 3 de 10 marcos encerrados. Main continua 9ad345a; PR #488 e PR #489 abertas, não integradas, ambas com base main; #489 contém cumulativamente os Marcos 2 e 3. Não mesclar ambas sem reavaliar sobreposição. Recomenda-se autorização explícita para integrar #489 como candidato cumulativo ou integrar #488 e revalidar a base/diff de #489, sem duplicação de alterações. Nenhum merge, release, distribuição ou deploy realizado.

### 6.18. Preparação do Marco 4 — editor de perfil

Auditoria inicial somente leitura de ProfileV3.kt no candidato e621427 (blob 425c85c16a51ac383df7570ccb4f44886d86feee): editor unificado já tem campos nome/bio compartilhados, rascunho de identidade em rememberSaveable(uid), opcionais em memória, preview, controle de consentimento, confirmação de descarte, carregamento com nova tentativa, transação com proteção contra alterações concorrentes e checagem de sessão. Não recriar tais funções. Avaliar consistência de rascunhos opcionais, comportamento em recriação e troca de conta, descarte nos fluxos legado/unificado, mensagens de validação e recuperação de erro, sem enfraquecer privacidade, limites, transações ou piloto Perfil QA. Não persistir conteúdo sensível em armazenamento novo por padrão. Priorizar cobertura de regressão e correções comprovadas. Marco 4 permanece 0% até implementação verificável. Sem nova branch ou alteração funcional nesta preparação; preservar o candidato verde enquanto se define a integração autorizada.

### 6.19. Integração autorizada dos Marcos 2 e 3 (28/11/2026)

Autorização explícita do titular nesta conversa: "Autorizo Merge." Pré-validação: PR #489 aberta, draft, mergeable, base main 9ad345aafda3504a5f2812213edc6622c8189e9c, head e621427a593a5b14effa922ec8cc0cdad3166a84, 16 workflows concluídos (13 success, 3 skipped) e 30 check-runs concluídos (27 success, 3 skipped). Comparação com a base: 13 arquivos, sem alterações de workflow ou Firebase. O candidato contém a0fed625ada49f0bf8cbd6f2fc59cd178e0a943f da PR #488 como ancestral.

PR #489 marcada ready for review e integrada pelo método merge (não squash), com SHA esperado do candidato e conferência da base imediatamente antes da operação. Resultado confirmado: [merge d7c8ac71b91d35198af869cbf40a4d6a9aaf7acd](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/d7c8ac71b91d35198af869cbf40a4d6a9aaf7acd), pais 9ad345a e e621427; main aponta para o merge; árvore 65fde296c27563f2da73eb616943e43e0093259c é idêntica à árvore homologada do candidato. [PR #489](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/489) e [PR #488](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/488) estão fechadas e merged=true no mesmo commit. Não foi necessário segundo merge ou fechamento manual; branches não foram excluídas.

CI automático pós-merge: [build Android](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46199720472), CodeQL 46199720540, versão 46199720508 e segurança 46199720492, todos inicialmente em andamento. Não foi disparado workflow manual de assinatura, publicação ou distribuição. A compilação automática da main é consequência do merge e não constitui publicação. Progresso permanece 35%: integração não aumenta novamente o peso dos marcos já concluídos. Marco 4 permanece 0%, preparação documentada na seção 6.18.

### 6.20. Marco 4 — editor, descarte e visibilidade (28/11/2026)

Main d7c8ac7: cinco workflows pós-merge concluídos com sucesso, incluindo build Android, CodeQL, versão, segurança e relatório consolidado. Nenhuma publicação ou distribuição realizada. Base do Marco 4 confirmada antes da escrita.

Auditoria focal: PerfilQaPilot mantinha os campos em memória após cancelar, podendo reabrir o rascunho descartado; navegação para histórico desmontava o editor, e durante salvamento o controlador podia rejeitar a sessão se essa navegação fosse acionada. ProfileV3 permitia apagar o santo mantendo a chave saint em visibleFields, deixando inválido o formulário e desabilitada a opção de retirar visibilidade. O editor unificado não marcava visualmente o nome inválido. O modo opcional sem identidade preserva contrato auditado: Fechar explicitamente descarta (teste ProfileV3ConsentEmulatorUiTest exige isso); fechamento acidental por voltar/fora agora pede confirmação se houver alteração opcional.

[PR #490](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/490), draft, base main, [commit 030e8ae](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/030e8ae89a0139caa332163c05caf21b49edd798). Quatro arquivos existentes:
- ProfileV3.kt: withSaint remove apenas saint de visibleFields ao limpar o texto; conserva frase privada e outras opções, sem tornar visível ao redigitar; marca nome inválido e protege fechamento acidental. Transações, consentimento e projeção preservados.
- PerfilQaPilot.kt: inicializa campos com o snapshot ao reabrir, confirmação de descarte e proteção de voltar; bloqueia histórico enquanto edita/salva, marca nome inválido. Mantém botão salvar sem mudança, contrato de normalização e no-op, logout explícito e regras de acesso.
- PerfilQaSaveEmulatorTest.kt: editar/cancelar/continuar/descartar/reabrir, histórico indisponível durante edição e ausência de escrita privada/pública.
- ProfileV3SessionEmulatorUiTest.kt: limpar santo publicado e salvar; comprovar remoção da visibilidade/projeção preservando apresentação e consentimento.

Validação local real: Kotlin compilou e executou modelo mínimo da transformação withSaint, 6/6 verificações (limite, limpeza, preservação da frase e demais opções, não republicar ao redigitar). Não representa compilação Android do arquivo completo. Sem Android SDK/Gradle/emulador disponíveis; CI necessário. Diff verificado, blob protegido ProfileV3ConsentEmulatorUiTest.kt permanece 76010ef72767a569a3e745b0779686d7d44ae17a. Nenhum arquivo novo, dependência, regra, workflow ou acesso remoto alterado. Gatilhos automáticos da PR: consulta inicial 13 execuções ({"in_progress":6,"skipped":3,"success":4}).

Progresso estimado 60% do Marco 4, 41% geral: correções iniciais e testes escritos, homologação pendente. Restam revisão de isolamento de rascunho e callbacks por sessão, recuperação de erro/concorrência e validação dos três editores; não criar persistência de dados opcionais sensíveis sem necessidade. Não declarar Marco 4 concluído antes das evidências. Main preservada; merge e publicação exigem autorização distinta.

### 6.21. Marco 4 — isolamento de sessão e retorno tardio (28/11/2026)

Primeiro candidato 030e8ae: 13 workflows concluídos, 9 success, 3 skipped, 1 failure. [QA Perfil V3](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46200194188) aprovado nos jobs Firestore e Android; log confirma ProfileV3SessionEmulatorUiTest aprovada, incluindo regressão de limpeza de devoção. [QA Android amplo](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46200194089): PerfilQaSaveEmulatorTest (incluindo cancelamento), ProfileEditorUiTest, ProfilePhotoUiTest, EmailVerificationAndroidUiTest e DesignV2UiTest aprovados. Três grupos falharam por cenários distintos: AtrioConversasTrocaContaEmulatorUiTest (timeout 30 s), ProfileLayoutUiTest.registrationWelcomeKeepsActionsReachableOnCompactScreenWithLargeText (divergência de DpRect já observada no Marco 2), WelcomeVitralUiTest.realWelcomeNavigatesToLoginAndRegistrationInAllSixSeasons (IllegalStateException de attach/detach do Compose). Causa e relação com o editor não comprovadas. Preservar testes, investigar se reproduzir no novo candidato, sem aumentar timeout, enfraquecer asserções ou repetir indiscriminadamente.

Achado de ciclo de vida: o editor legado já invalida seu ProfileEditorSession no descarte da composição. O V3 verificava somente a identidade do FirebaseUser, insuficiente para distinguir uma janela antiga desmontada de outra janela aberta para a mesma sessão autenticada. Reaproveitamento da classe existente, tornada internal no mesmo arquivo, sem novo componente. V3 guarda marcador por db/auth/uid/actor, invalida no listener de mudança de conta e no onDispose, verifica validade nos três callbacks (carregamento, salvamento, retirada de consentimento) e nos dois disparos de ação. Estados de rascunho/feedback/referência original ligados à instância de edição; rememberSaveable existente de nome/bio recebe também esse marcador como input em recomposição. Não se adicionou persistência de campos opcionais. A guarda bloqueia efeitos tardios na interface, não cancela uma transação já enviada ao Firestore.

[Commit a15b060](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/a15b060b7914d42817092d77e5462bcf290472d4) na PR #490: três arquivos existentes alterados (ProfileScreen.kt, ProfileV3.kt, ProfileV3SessionEmulatorUiTest.kt). Nova regressão em Firebase Emulator: editar a apresentação da primeira conta, sair, abrir editor da segunda conta no mesmo FirebaseApp, verificar nome/bio e botão de salvar, voltar à primeira conta e confirmar dados privados e públicos intactos. Teste não força retorno tardio de transação; a verificação de validade do marcador foi exercitada localmente com Kotlin em modelo mínimo (7/7, identidade de objeto, logout, invalidação, reabertura). Não equivale a compilação Android nem execução do novo teste. Blob auditado ProfileV3ConsentEmulatorUiTest.kt mantido 76010ef72767a569a3e745b0779686d7d44ae17a. Sem novos arquivos no repositório, dependências, regras ou workflows. CI acionado automaticamente no novo SHA: 13 execuções na consulta ({"success":4,"in_progress":6,"skipped":3}).

Progresso estimado 80% do Marco 4, 43% geral; falta revisar recuperação de erros/concorrência e comprovar CI do candidato final, inclusive teste real de troca de conta. Main d7c8ac7 preservada, PR #490 draft. Não integrar ou publicar sem autorização específica.

## 7. Evidências e referências internas

- [Gradle da base](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/9ad345aafda3504a5f2812213edc6622c8189e9c/app/build.gradle.kts)
- [Código Android da base](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/tree/9ad345aafda3504a5f2812213edc6622c8189e9c/app/src/main/java/br/com/atriocatolico)
- [Perfil V3](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/9ad345aafda3504a5f2812213edc6622c8189e9c/docs/perfil-v3.md)
- [Perfil QA — regras e limites](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/tree/9ad345aafda3504a5f2812213edc6622c8189e9c/firebase/qa-perfil)
- [Regras gerais versionadas](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/9ad345aafda3504a5f2812213edc6622c8189e9c/firestore.rules)
- [Testes de segurança](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/tree/9ad345aafda3504a5f2812213edc6622c8189e9c/tests/security)
- [Testes Android](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/tree/9ad345aafda3504a5f2812213edc6622c8189e9c/app/src/androidTest/java/br/com/atriocatolico)
- PRs históricas de referência: [#396](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/396), [#397](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/397), [#398](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/398), [#406](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/406), [#411](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/411). Não presumir status de merge ou CI atual a partir das descrições.

## 8. Registro cronológico

| Data | Atividade | Resultado / evidência |
| --- | --- | --- |
| 28/11/2026 | Planejamento e modelo visual conceitual | Dez marcos definidos; design ainda não implementado |
| 28/11/2026 | Marco 1 — auditoria estática | Base 9ad345a, inventário, triagem; 80% do marco / 8% geral estimados |
| 28/11/2026 | Criação deste documento | Registro de acompanhamento; sem alterações de código funcional |
| 28/11/2026 | Encerramento documental do Marco 1 | Revisão de regras, testes e CI; achados A01–A04 e portão do Marco 2; 100% do marco / 10% geral |
| 28/11/2026 | Marco 2 — extração inicial | PR #488, b08bf25; 80% do marco / 18% geral estimados; aceite pendente |
| 28/11/2026 | Marco 2 — isolamento de sessão | PR #488, 645f32e; CI anterior verde, retificação A01, proteção A02 e novos testes; 90% do marco / 19% geral estimados |
| 28/11/2026 | Marco 2 — preservar evidência auditada | PR #488, c2b6648; blob protegido restaurado, suíte de sessão independente; homologação pendente |
| 28/11/2026 | Marco 2 — conciliar partição do runner | PR #488, a0fed62; nova suíte aprovada em c2b6648; corrigido contrato offline; 95% do marco / 19,5% geral |
| 28/11/2026 | Marco 2 — reexecução seletiva | Partição e suíte focal aprovadas no a0fed62; dois workflows com falhas diagnosticadas, reexecução aceita; 95% / 19,5% |
| 28/11/2026 | Segunda tentativa do CI | Item 15 aprovado; QA Android ainda in_progress; preparação documental do Marco 3 |
| 28/11/2026 | Encerramento do Marco 2 | Candidato a0fed62, 13 workflows aprovados, 3 dispensados, zero falhas; 100% do marco / 20% geral |
| 28/11/2026 | Início Marco 3 — cabeçalho | PR #489, 3df50e7; 20% do marco / 23% geral, implementação inicial sem homologação visual |
| 28/11/2026 | Marco 3 — participação | PR #489, c9e8adf; dois cartões agrupados, testes de navegação e flags; 40% do marco / 26% geral, CI pendente |
| 28/11/2026 | Marco 3 — coerência dos cartões | PR #489, 8ce84a3; componentes reutilizados, regressões reforçadas; 60% do marco / 29% geral, CI pendente |
| 28/11/2026 | Marco 3 — acessibilidade e contraste | PR #489, 1a2410b; auditoria local aprovada e testes Android adicionados; 80% do marco / 32% geral, CI pendente |
| 28/11/2026 | Marco 3 — evidências de tela compacta | PR #489, 104f648; parser local e contraste aprovados, dois workflows manuais pendentes; 80% / 32% |

| 28/11/2026 | Encerramento Marco 3 | PR #489, e621427; 13 execuções aprovadas, 3 dispensadas, zero falhas; 100% do marco / 35% geral |

| 28/11/2026 | Integração autorizada Marcos 2 e 3 | PRs #488 e #489 merged; main d7c8ac7, árvore idêntica ao candidato e621427; CI pós-merge iniciado; 35% geral |

| 28/11/2026 | Marco 4 — correções iniciais | PR #490, 030e8ae; CI pós-merge anterior verde, 6 verificações locais do modelo aprovadas, dois testes novos; 60% do marco / 41% geral |

| 28/11/2026 | Marco 4 — isolamento de sessão | PR #490, a15b060; modelo Kotlin 7/7, regressão de troca de conta escrita; 80% do marco / 43% geral, CI pendente |

### Modelo para futuras atualizações

- Data, marco e objetivo:
- Estado e progresso ponderado:
- Base, branch, issue/PR e SHA:
- Arquivos alterados e justificativa:
- Testes executados, ambiente, resultados e links:
- Riscos, pendências, custos e autorizações:
- Próxima tarefa:

## 9. Próxima ação

Prosseguir Marco 4: conferir o CI do candidato a15b060 na PR #490, revisar cobertura de recuperação de erro e concorrência e investigar falhas amplas se reproduzidas. Não alterar testes auditados, integrar ou publicar sem autorização específica.
