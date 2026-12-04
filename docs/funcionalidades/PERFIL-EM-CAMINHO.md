# Perfil V5

**Atualização:** 04/12/2026, horário de Brasília  
**Base Android conferida:** `5fb0dbc5b47cddb57ddccfb93a68d2e42c1ecf27` na `main`  
**Ambiente inicial:** QA Geral Celular local, opt-in `ATRIO_QA_PROFILE_V5=1`, desligado por padrão.  
**Estado:** código do Perfil V5 integrado à `main` em `6c63446d`, desligado por padrão. QA64 ainda sem APK, publicação ou homologação no aparelho.

## O que vamos entregar

Levar a proposta **Vitrais em Luz** ao perfil autenticado do Átrio. Manter a identidade da pessoa e as mesmas ações em todos os temas. Alterar só a apresentação: vitral, tratamento de luz, rótulo e cor de destaque. A tela preserva foto/iniciais, edição, publicações, itens salvos, preferências e acessos administrativos conforme as regras e os destinos atuais.

- **Perfil:** cabeçalho com tema identificado em texto e imagem decorativa; identidade e ação de editar; cartão com a trilha em destaque; atalhos de participação.
- **Trilhas e insígnias:** usar os dados e fluxos existentes. Não inventar pontos, níveis, insígnias ou contagens. Distinguir carregamento, ausência de progresso, erro com nova tentativa e dados confirmados. A arte não substitui nem repinta medalhas oficiais.
- **Fora do escopo:** Firebase novo, regras ou dados de produção, nova fonte remota, ranking, alteração de assinatura, dependência paga ou publicação automática. O Chat 2.0 é independente: não incluir alterações no [PR do Chat 2.0 #588](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/588) nem usar seu andamento como requisito artificial.

## Temas e recursos previstos

| Identidade | Motivo do vitral | Fonte do tema |
| --- | --- | --- |
| Advento | Cruz dourada sobre vidro violeta | `ADVENT` |
| Natal | Estrela de Belém em vidro marfim e âmbar | `CHRISTMAS` |
| Quaresma | Cruz sóbria em vidro ameixa | `LENT` |
| Tríduo Pascal | Cruz escura em vidro grená | `TRIDUUM` |
| Tempo Pascal | Círio iluminado em vidro branco e dourado | `EASTER` |
| Tempo Comum | Ramo de oliveira em vidro verde | `ORDINARY` |
| Átrio institucional | Rosácea em vinho e ouro | `ATRIO`, identidade visual, não tempo litúrgico |

Reutilizar [`LiturgicalCalendarBR`](../../app/src/main/java/br/com/atriocatolico/LiturgicalCalendarBR.java), [`LiturgicalTheme`](../../app/src/main/java/br/com/atriocatolico/LiturgicalTheme.kt) e `LocalLiturgicalDay`. Não duplicar o calendário nem alterar as exceções existentes. O perfil deverá reagir ao mesmo `LocalLiturgicalDay` que já muda com o calendário do Átrio, inclusive na virada da data e depois de retomar a atividade. Não persistir uma segunda data ou seleção automática só para o perfil. O realce vermelho de uma celebração não muda por si só seu rótulo de tempo litúrgico. O mapa acima descreve as paletas da interface; não prescreve cor litúrgica para uma celebração.

## Marcos e critérios

**Progresso: 85%.** Pesos representam aceite comprovado, não volume de código nem tempo decorrido.

| Marco | Peso | Estado | Critério de aceite |
| --- | ---: | --- | --- |
| 1. Design e escopo | 20% | Concluído | Duas coleções de sete telas editáveis e PNG-matriz transparente, com a primeira versão de Advento preservada em acervo privado. |
| 2. Preparar os vitrais para Android | 20% | Concluído (recursos preparados e conferidos) | Extrair sete recursos individuais; verificar procedência e permissão de inclusão no repositório público/app antes de subir; registrar SHA-256, dimensões e bytes. Avaliar WebP estático transparente, sem texto embutido nem dependência de rede. Meta inicial: até 1 MiB para o conjunto, sujeita à comparação visual e à medição do APK. |
| 3. Integrar a UI em QA | 30% | Concluído em candidato de QA local no [PR #590](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/590) | Ligar o novo visual ao [perfil autenticado](../../app/src/main/java/br/com/atriocatolico/ProfileScreen.kt), aos dados de [contribuição](../../app/src/main/java/br/com/atriocatolico/ContributionUi.kt) e à paleta existente. Opt-in isolado, sem mudanças em regras, permissões ou fluxos atuais. Fallback sem imagem não bloqueia a tela. |
| 4. Validar o candidato | 15% | Concluído em emulador: artes reais no laboratório privado e dois ensaios de interação aprovados no Actions | Testar as sete correspondências de arte, exceção de cor, virada de data com o perfil já aberto, retomada da atividade, modos claro/escuro, texto ampliado, hierarquia de leitura, carregamento/erro e preservação de edição, trilhas e atalhos. Validar rede ausente, contraste AA para texto, alvos de toque de 48 dp e tamanho do APK. Registrar SHA/PR e resultado no Actions. |
| 5. Homologar no celular | 15% | Pendente | Testar em Android real com opt-in de QA, confirmar TalkBack, texto ampliado, abertura sem atraso perceptível e preservação das ações. Registrar o SHA da compilação e o SHA do artefato; ambos devem corresponder ao commit homologado. Produção e publicação são decisões separadas. |

## Evidências e próximos passos

- **Design:** coleção vetorial e coleção Vitrais em Luz (ilustrações geradas pelo criador de imagens do GPT a partir da referência visual do projeto), com nome e progresso fictícios. Arquivos originais, exportações e links editáveis permanecem em armazenamento privado; não incluir links privados, fotos de usuários, credenciais ou dados fictícios como se fossem reais no PR.
- **Código, testes e distribuição:** candidato em branch isolada; testes JVM e suíte Android do cabeçalho aprovados, além do APK de laboratório com assinatura de depuração. Não há APK com assinatura permanente, publicação ou instalação deste redesign. Não confundir a proposta com a configuração atual do perfil e do calendário.
- **Próximo passo:** homologar no celular com o candidato de QA apropriado e requalificar o arquivo auditado antes do merge. O APK de laboratório com assinatura de depuração não substitui uma atualização do QA Geral distribuído. A publicação das artes no repositório público e a distribuição do APK requerem decisões separadas.
- **Reversão planejada:** desligar o opt-in no QA ou reverter o PR de interface. Sem migração ou alterações em dados.
- **Atualização do registro:** em cada avanço verificável, registrar data, marco, SHA/PR, ambiente, link do teste, resultado e próximo passo. Recalcular a porcentagem somente quando o critério de aceite do marco estiver cumprido. Sem agendamento.

## Evidência técnica do marco 2

Sete WebP estáticos de **288 × 492 px**, com **410.286 bytes no total** (400,7 KiB; meta de 1 MiB). Canal alfa idêntico ao recorte PNG em todos os arquivos. Conversão conferida por decodificação, comparação visual dos sete motivos e PSNR de 34,16 a 36,96 dB na região com alfa ≥ 128. Esse é o peso dos arquivos, não o aumento medido de um APK. Pacote privado com artefatos, manifesto e prévia.

| Temporada | Recurso proposto sob `res/drawable-nodpi` | Bytes | SHA-256 |
| --- | --- | ---: | --- |
| `ADVENT` | `perfil_v5_vitral_advento.webp` | 57320 | `8bc914568a7553cd7dc40b4b7df0a1c0cea0fa3250142fadd773ce16760b8c39` |
| `ORDINARY` | `perfil_v5_vitral_comum.webp` | 59916 | `142f3ac2b08339f81ed038653c3c5c51cffdfde29f2ed19453fede76fb395bd2` |
| `ATRIO` | `perfil_v5_vitral_institucional.webp` | 56762 | `1d146b4a480d79ae08aa80b28715e38ee74d3f56cf442e65079b385b45926dc4` |
| `CHRISTMAS` | `perfil_v5_vitral_natal.webp` | 68680 | `bde2d499948c30796461882d3c69055a750dee853d1bed5fbdacf5b44aa790f9` |
| `EASTER` | `perfil_v5_vitral_pascal.webp` | 60562 | `5ca8c4c4e4eb7b8f017aba74a794eabd99801e170fa076d4b4925d14d6e8a149` |
| `LENT` | `perfil_v5_vitral_quaresma.webp` | 53704 | `78e836cc5acb0f510a531ea619ec94ce4aa55ca56e3077465b48c8e7b1c31be8` |
| `TRIDUUM` | `perfil_v5_vitral_triduo.webp` | 53342 | `50e7cf0925e7d6e88f223c4ad99787266ce5f1710aea2adb6d3b0d9d6b92cabf` |

**Origem e permissão:** imagem-matriz original gerada no ChatGPT com referência criada para o Átrio, sem fotografia, marca de terceiros ou bancos de imagem incorporados aos recortes. A referência fornecida ao gerador tinha dados fictícios e o pacote contém somente os vitrais. [Termos de Uso da OpenAI](https://openai.com/policies/terms-of-use/) consultados para verificar a possibilidade de uso da saída pelo usuário, na medida permitida pela lei; isso não é garantia de exclusividade nem de ausência de direitos de terceiros. Antes de colocar os arquivos na branch pública, registrar a decisão do mantenedor sobre sua distribuição pública e a licença/aviso aplicável às artes. Não publicar a imagem-matriz ou os links privados como parte do PR.

SHA-256 do PNG-matriz privado: `13094118a46eabdebfd0a96d5a7113a69e19e52184393d35070b5a6681ede8a8`.

## Evidências do marco 3

- [PR #590](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/590), candidato `651f29d643096b73a043b0d724b8f27ee45f515e`, base `5fb0dbc5b47cddb57ddccfb93a68d2e42c1ecf27`. Cabeçalho consome `LocalLiturgicalDay`, mantendo o motivo na estação mesmo quando o dia muda a cor. O calendário e o provedor partilhado não foram editados. A seção Minha caminhada reaproveita metas e dados da contribuição, sem tratar cache offline como zero. Sem mudança de permissões ou navegação.
- Opt-in `ATRIO_QA_PROFILE_V5=1`, só QA Geral Celular local, depurável, sem Firebase remoto ou push. Os sete WebP e o pacote de validação permanecem privados. O candidato público usa fallback legível enquanto o overlay de artes não está presente.
- Sete testes JVM (calendário e política do Perfil V5) e quatro de roteamento CI passaram no ambiente de desenvolvimento. [Suíte Android](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/47249784130) acionada para o candidato, com todos os quatro jobs aprovados. Os dois testes do cabeçalho passaram no Android 15 ([job de perfis](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/47249784130/job/144762262807)): troca do dia fornecido pelo calendário sem remontar a tela com fonte 200% e preservação da Quaresma quando o realce fica vermelho. A suíte usa a branch pública, sem as sete artes, e exercita o cabeçalho diretamente. Isso não homologa o perfil completo com o opt-in e as artes no celular.
- [Item 13](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/47249784003): falhou na comparação histórica de arquivos antes da suíte. O candidato não muda `AtrioConversations.kt`, mas altera `ContributionUi.kt`, que faz parte dos arquivos de comparação exata do Item 13. A trava permanece inalterada. Dos onze blobs históricos verificados no laço da trava, somente `ContributionUi.kt` diverge (de `857a2650` para `f76dd289`). A revisão independente não foi executada porque o Codex não inicializou neste ambiente; a trava e a referência auditada permanecem intactas. O merge continua bloqueado até a requalificação.
- **Artes privadas:** os sete WebP compilaram e foram vinculados a um pacote de ensaio que contém só os recursos, com AAPT2 2.20-14304508 (Android SDK 36) no Debian. O pacote reconheceu os sete nomes e preservou todos os SHA-256. Esse ensaio não é a compilação nem a instalação do aplicativo.
- [Item 15](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/47249783981): contrato Firebase e cenário Lúcia aprovados; cenário Android `age18` falhou com lista vazia ao verificar a notificação. O fato de o Perfil V5 estar desligado neste workflow não prova a causa. Foi solicitada uma única nova execução do job que falhou, sem alterar o teste ou o check.
- **APK de laboratório, privado:** Debian, Gradle 8.13, JDK 17, SDK 36; `:app:assembleQaGeral` concluído. Árvore pública do candidato `651f29d6` (`e5ca80f34e30113bb4781b556904ab39d86fda56`), mais somente o overlay privado dos sete WebP, sem configuração Firebase oficial. Validado: pacote `br.com.atriocatolico.qageral.celular`, `versionCode=37`, Perfil V5 ativo, Firebase remoto e push desativados, assinatura Android Debug, sete hashes dos WebP idênticos aos do manifesto. Tamanho do APK: **34.872.414 bytes**; SHA-256: `2fa2726472beb165be19b7c7724f0e3ff631d85c03ff235db4a550a0f5acdf9b`. A versão deste laboratório não é uma atualização do QA Geral distribuído. Não foi publicada nem instalada.

## Evidências parciais do marco 4 (04/12/2026)

- Laboratório privado no Debian, Android 11 (API 30) emulado por software, conta fictícia e somente Firebase Emulator. O APK de laboratório foi instalado nesse emulador; nada foi instalado em aparelho real, publicado ou enviado ao GitHub. Os sete WebP do APK foram verificados por SHA-256.
- **Aprovados no candidato `651f29d6`:** virada civil real de Advento para Natal com a tela aberta e atualização para Tempo Comum na retomada; renderização dos sete vitrais com fonte a 200%, alternando claro/escuro, com artes decorativas sem descrição redundante e preservação do rótulo da Quaresma com realce vermelho. **Falha reproduzida:** o botão Editar perfil media 40 dp no teste de interface, abaixo dos 48 dp do critério. Execução local: 3 testes, 1 falha.
- **Correção e reensaio:** [`00f9f16b`](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/00f9f16b2246becdf30dbcd5436ae64a4b4cafce) aplica 48 dp ao botão Editar somente com o Perfil V5 ativo; não altera o comportamento padrão nem a trava do Item 13. No mesmo teste com a correção, passaram a verificação dos 48 dp, a abertura e o cancelamento do editor, o estado sem pontos e o progresso confirmado de 15/30. O botão de trilhas também passou nos 48 dp, mas a asserção de visibilidade da tela de trilhas após o toque falhou; ainda não há diagnóstico da causa. Os passos de perda/retorno de rede não foram alcançados. Naquela rodada o progresso permaneceu em 70%.
- **Proveniência:** APK de laboratório do primeiro ensaio: SHA-256 `e5c8eecf5b2fda631683e88ee2c7d12e1ef16aab0756ee464294954327b685d0`. APK corrigido: **37.053.034 bytes**, SHA-256 `0b4ffae9378e5150eec1b711fa48e21118973fa73bbb7ae44b4c9d318dbdf31b`. Variantes de depuração com artes privadas; estes resultados não comprovam QA físico nem aprovação dos checks do PR corrigido. Nenhuma mudança em regras, Firebase oficial ou publicação.

### Fechamento do marco 4

- [GitHub Actions, Android 15](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/47320113766/job/144997140117): **2 testes aprovados** em `4fd949c1ca2527503661b9768887b6ddc21fcbea`, ramo isolado de ensaio baseado no candidato `00f9f16b2246becdf30dbcd5436ae64a4b4cafce`. As únicas adições à revisão foram testes e automação de QA; o código do aplicativo e as regras de Firestore são os mesmos. Os vitrais reais ficaram privados. O runner gerou formas sintéticas de mesma proporção para exercitar a geometria do cabeçalho no mesmo tamanho de tela do laboratório.
- **Trilhas:** o alvo de 48 dp foi verificado com o botão visível. O toque físico em **Ver as 3 trilhas** abriu **Insígnias de contribuição** e **Voltar ao perfil** restaurou o perfil. O resultado anterior não se repetiu nesse fluxo; a causa da discrepância entre os ensaios não foi atribuída ao produto sem evidência.
- **Reconexão:** ao interromper a rede do cliente Firestore, o perfil deixou de exibir os 15/30 pontos do cache como confirmados. A fixture no servidor emulado foi atualizada durante a desconexão. Ao reconectar, o perfil exibiu 35/65, sem manter o valor ou erro anterior. Sem acesso ao Firebase oficial e sem APK publicado.
- O conjunto de evidências privadas com as artes reais e dos dois cenários focais completa **85%** do plano. Falta a homologação física do marco 5. Essa suíte não substituiu o controle do Item 13, que foi requalificado e aprovado separadamente antes do merge.

## Preparação da integração e do próximo QA Geral (04/12/2026)

- Ordem definida: integrar o código na `main`, depois compilar a próxima rodada do QA Geral com o Perfil V5 ativo. A última rodada emitida foi QA63. Os vitrais reais ficam no overlay privado; nenhum WebP foi acrescentado ao repositório público.
- **Requalificação:** [suíte paralela do Item 13](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/47321641422/job/145002346273), 10 testes Android aprovados no candidato `00f9f16b`, mais verificação JVM. Confirmados o hash histórico de contribuição, o hash do candidato, os demais arquivos fixados e o workflow oficial inalterado durante a prova. [Codex](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/590#issuecomment-7409697600) revisou o mesmo SHA, sem achados relevantes.
- **Check oficial:** [`c1287d0a`](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/c1287d0a3a01f650c45c722bc0bcb5a1d382e75f) mantém a comparação com o histórico e fixa o único novo hash de `ContributionUi.kt`; não enfraquece a auditoria nem muda o código do app. A execução oficial e os demais checks permanecem obrigatórios antes do merge.
- **QA64, sem APK emitido:** [ramo de preparo](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/tree/qa/perfil-v5-qa64-preparo), revisão `79c8dcc5`. A habilitação é exclusiva da rodada funcional 64, com o Firebase cadastrado de QA Geral, cinco abas e sem push. O build exige o Perfil V5 e os SHA-256 exatos dos sete recursos, mantendo o V5 desligado nos demais modos. O pacote é o mesmo do QA63, com `versionCode=64`. Oito testes Java passaram localmente; a checagem Gradle está separada e não gera APK. O fluxo protegido de emissão atual ainda está fixado em QA63; não foi acionado nem reutilizado para se passar por QA64.
- **Overlay privado:** sete WebP conferidos. Pré-validação local extraiu só as entradas esperadas em diretório isolado e recusou pacote divergente. Nenhuma configuração Firebase, chave, arte privada ou APK foi publicado. A compilação oficial depende da integração e da entrega do overlay ao ambiente protegido. Assinatura e instalação física seguem etapas distintas.

### Integração concluída; emissão QA64 em preparação

- [PR #590](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/590) integrado à `main` em [`6c63446d`](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/6c63446d9797aa5227fcc436edfa711e4710f2c1). Aprovaram-se os checks obrigatórios, o Item 13 oficial requalificado e o teste atual de TalkBack. O primeiro teste de abertura falhou ao destruir a atividade; o [reteste focal no mesmo código](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/47326165753/job/145017752968) passou. A falha original continua registrada no Actions; nenhuma proteção foi removida.
- [PR #591](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/591), cabeça `b27b4030f8aef4f345345d410367f5f4ec0b0e6b`: prepara a rodada 64 com Perfil V5 ativo, cinco abas, Feed 2.0, pacote de QA registrado e sem push. Possui compilação manual protegida, restrita ao proprietário, à `main` e ao SHA exato, com APK sem assinatura e transporte cifrado. O overlay privado foi conferido localmente, incluindo recusa de pacote divergente; o workflow ainda não recebeu o overlay nem foi disparado. O commit da integração do perfil não habilita o V5 em produção.
- A compilação do próximo QA Geral ainda depende dos checks da rodada 64 e da janela protegida do proprietário para provisionar o overlay privado e disparar o build. O artefato de instalação exige assinatura em etapa separada. Sem APK QA64 publicado e sem instalação em aparelho; progresso funcional em 85%.
- **QA64, revisão atual:** [PR #591](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/591) em `d76b4968d77f9d13599cb121aad01238c75e067c`. O verificador de origem diferencia explicitamente os produtores das rodadas 63 e 64, preservando recusa de troca de produtor, rodada não suportada, hash divergente, origem que não seja a main e artefato expirado. Dois testes da verificação passaram localmente. [Codex](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/591#issuecomment-7410478819) revisou a correção sem achados relevantes; a rota de assinatura não foi habilitada para QA64.
- **Bloqueio temporário de CI:** [Avisos de Conversas](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/47327560077/job/145022572991) e o primeiro ensaio de [Piloto QA](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/47327560087) foram interrompidos antes dos testes por HTTP 429 no Maven Central. Foi solicitada uma repetição somente do job do piloto. O PR QA64 não foi integrado nem se abriu a janela protegida de emissão. O APK QA64 continua não compilado.

- **QA64 integrado à main:** [PR #591](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/591), [commit `5032dd0c`](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/5032dd0c5f5e5ed2ba20cdc748cf414210fbad5c). Os cinco checks obrigatórios, Piloto QA, Item 15, três bots e a [repetição focal de Avisos](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/47327560077/job/145028294404) passaram. A conversa do Codex foi marcada como resolvida após confirmar a correção do produtor. Aguardam-se envio dos vitrais ao ambiente protegido e disparo pelo proprietário. Nenhum APK QA64 foi compilado, assinado ou publicado.
- **QA64 compilado:** [execução protegida 47331020559](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/47331020559), revisão `5032dd0c5f5e5ed2ba20cdc748cf414210fbad5c`. Confirmados pacote de QA, versão 64 e saída cifrada sem assinatura (artefato `15838109419`). Ainda não há APK instalável: a rota protegida continua limitada ao QA63. Sem publicação em produção.
