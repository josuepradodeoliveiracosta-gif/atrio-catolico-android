# ÁtrioPerfilV4

> Documento vivo de planejamento, auditoria, implementação e homologação do Perfil V4 do Átrio Católico. Atualizar este mesmo arquivo a cada avanço, com evidências e pendências explícitas. Não confundir planejamento, código integrado, testes, publicação e instalação.

**Última atualização:** 28/11/2026  
**Estado:** Marco 1 em andamento — auditoria estática  
**Progresso ponderado estimado:** 8% (0 de 10 marcos encerrados)  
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

`[█░░░░░░░░░░░░░░░░░░░] ~8%` (barra ilustrativa; percentual ponderado é a referência).

| Marco | Peso | Progresso | Entrega e critério de aceite |
| --- | ---: | ---: | --- |
| 01. Auditoria e inventário | 10% | 80% | Base fixa, inventário, licenças, contratos de segurança e cobertura de testes revisados |
| 02. Arquitetura compartilhada | 10% | 0% | Reutilização de componentes sem ampliar indevidamente permissões do piloto |
| 03. Modernização visual | 15% | 0% | Design Compose acessível com todos os destinos existentes |
| 04. Editor de perfil | 10% | 0% | Preservar validações, consentimento, rascunhos, erros e troca de conta |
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
- [ ] Concluir revisão dos contratos de segurança e cobertura de testes; registrar eventuais lacunas.

## 6. QA, segurança e custos

O Perfil QA existente é um piloto restrito, com e-mail verificado, edição própria de nome/apresentação e leitura de discussões próprias. Suas regras versionadas negam os demais recursos, inclusive campos privados V3, selos, fotos e chat. Não ampliar regras apenas para facilitar testes. Usar QA Geral local com Auth/Firestore Emulator para os fluxos completos V3/V4, mantendo ambientes, pacotes, credenciais e dados separados. Verificar estado real das regras remotas somente por consulta autorizada; nenhuma implantação é necessária para este marco.

Casos obrigatórios: titular versus visitante; publicação e ocultação atômicas; retirada de consentimento sem perda de dados legados; visitante offline/reconexão; troca de UID e respostas tardias; bloqueio e denúncia; selos sem elevação de privilégios; discussão indisponível/revalidação; recorte e limites de mídia; TalkBack e fonte a 150%; navegação e ausência de regressões. Não prometer revogação retroativa de cópias já obtidas por terceiros. Usar cache sensível somente conforme contrato e evidências de segurança.

Infraestrutura gratuita existente: Firebase Spark/emuladores, GitHub Actions conforme condições vigentes e componentes nativos. Cloudinary/Worker e custos precisam de verificação específica antes de eventual ativação. Nenhum novo billing.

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

### Modelo para futuras atualizações

- Data, marco e objetivo:
- Estado e progresso ponderado:
- Base, branch, issue/PR e SHA:
- Arquivos alterados e justificativa:
- Testes executados, ambiente, resultados e links:
- Riscos, pendências, custos e autorizações:
- Próxima tarefa:

## 9. Próxima ação

Concluir o Marco 1 revisando as regras e testes do Perfil V3 e do piloto Perfil QA, identificar lacunas de cobertura e fixar critérios de aceite do Marco 2. Nenhum teste de execução Android ou compilação foi realizado nesta auditoria estática. Não declarar marco concluído sem evidência correspondente. Nenhuma alteração de código funcional, Firebase ou produção é autorizada pela simples existência deste documento.
