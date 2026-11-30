# Navegação e publicação — candidata isolada

Referência estática: main 8486001772d4164734cce08f68bac0dd5c40b838, versão integrada 0.20.4/code39, release v0.20.4. A instalação real e as capturas ainda exigem aparelho/emulador.

## Mapeamento
- MainActivity.kt: enum Tab, AtrioBottomBar, HomeScreen e PublishScreen.
- OnlineAtrioApp.kt: OnlineCommunity, navegação, estados por UID, notificações, dois fluxos de publicação, flags.
- AtrioConversations.kt / QaConversationNotices.kt: chat e entrada autenticada de avisos; não remover os controles existentes.
- QaShopAccess.kt / QaShopScreen.kt: laboratório simulado. Não habilitar comércio em produção.
- ProfileChannel.kt / CommunityNewsFeed.kt: canal próprio e canais seguidos. As Rules negam listagem global de feed_channels.
- FeedPublicationEditor.kt: ProfilePublicationComposer, seleção de imagem e reconciliação de tentativa. Fechamento antigo não retorna ao feed.
- ProfileScreen.kt: entrada anterior de Conversas. Preservar caminhos internos e acesso aos Salvos/Fóruns enquanto habilitados.
- firestore.rules: as regras existentes continuam a decidir as permissões.

## Candidata
Opt-in apenas QA Geral local: ATRIO_QA_GERAL_BUILD=1 ATRIO_QA_NAVIGATION_PREVIEW=1. Compilar com :app:assembleQaGeral; usar exclusivamente Firebase Emulator com o projeto sintético. Não altera versão, regras, Firebase, assinatura ou APK oficial. Não usar flag em variante remota.
O fluxo autenticado do emulador terá a ordem Início, Chat (se permitido), Loja simulada, Canais (se feed ativo), Perfil. A publicação é um fluxo de Início, não uma aba. Canais usa o canal próprio e até 50 seguidos; catálogo geral depende de outra proposta e regras revisadas.
Preservar a navegação antiga quando o opt-in estiver desligado, incluindo modo demonstração e as variantes restritas.

## Evidência pendente
Compilação e testes CI; sessão sintética com a flag ligada, cinco abas, perfis e notificações, toques rápidos, retorno, confirmação/cancelamento/rede, imagens e rascunhos (imagem atual permanece em memória, não se promete persistência ao sair), TalkBack, fontes ampliadas, gestos, atualização e instalação limpa. Comparar com PDF. Não considerar produção liberada. Reversão: desativar a flag ou reverter o commit candidato, sem alterar configurações externas.

## Testes adicionados
- AtrioNavigationPreviewTest: ordem, oito combinações de visibilidade, seleção, isolamento em 40 combinações de build/flag.
- AtrioTypographyAccessibilityUiTest: seleção na nova barra com fonte 160% e ação Publicar com fonte 200%. A execução real desses testes deve ser comprovada por relatório CI; testes isolados não substituem fluxo autenticado.

## Rodada 2
- Preservar byte a byte AtrioConversations.kt (contrato item 13). A barra e o cabeçalho externo usam Chat; o título interno legado permanece até revisão específica do arquivo auditado.
- Reter imagem em memória da sessão do editor em Início; bloquear a navegação da candidata enquanto o envio estiver em andamento. Não prometer restauração do anexo após recriação do processo.
- Suíte focal opt-in: cinco destinos, seleção, Loja simulada, Canais, volta do editor, texto de rascunho e retorno após publicação. Não substitui homologação física, testes de anexos e notificações.
- Falha anterior do Item 15: Maven Central HTTP 429 no download de hamcrest-integration:1.3; não alterar dependências nem o gate por esse erro.

## Rodada 3 — evidências e restauração
- Candidata 46cd0f1: [teste focal aprovado](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46171568330), [três bots e acessibilidade aprovados](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46171568340). Item 15 voltou a falhar por HTTP 429; reexecução seletiva solicitada, sem alterar o gate.
- Nova rodada: anexo único JPEG até 180 KiB em saved instance state, vinculado ao UID; nenhuma persistência permanente nem garantia de restauração após fechamento explícito. A troca de conta deve limpar o anexo.
- Testes: recriação do estado, troca de UID, barra desabilitada no envio, toques repetidos, voltar do editor e contagem no servidor emulado. Capturar as cinco telas e o editor com dados fictícios, como artefatos de CI. A revisão visual contra o PDF e a validação em aparelho físico permanecem abertas.

## Rodada 4 — evidências e CI
- [Item 15 aprovado integralmente](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46173308332).
- [Suíte focal](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46173308764): 1/1 teste passou, 6 PNG extraídos; workflow falhou na interpretação de script multilinha pelo runner. Artefato preservado: 15274702292. Executar o pós-teste em Bash único, conferir os seis arquivos e registrar SHA256SUMS, sem mascarar o código de erro.
- [Regressão profiles](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46173308434): falha intermitente observada na asserção de tela de login após a participação. Aguardar tag e texto antes das asserções existentes; não relaxar requisitos de login ou alterar o fluxo. A causa de temporização é hipótese a confirmar na nova execução.

## Rodada 5 — validação integral do CI e proteção do editor
- Candidata 69ece21: 17 workflows aprovados, 3 ignorados pelos próprios gates; [revalidação Perfil V3](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46175234811) aprovada. Capturas do [workflow focal](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46175234626) conferidas; ainda faltam conteúdo interno completo e homologação física.
- Na prévia local, adiar consumo de abertura de Chat por aviso durante envio ou preparação do anexo. O efeito reage ao desbloqueio; preservar validação de sessão e UID existente. Testar a matriz de disponibilidade/visibilidade/bloqueio; o caso integrado de aviso durante envio ainda exige prova. Sem alteração de regras, autorização de avisos ou módulo auditado do Chat.
- As evidências pertencem ao SHA anterior; novo CI obrigatório antes de aceitar a correção. A prévia continua opt-in local; não constitui autorização de deploy, assinatura ou publicação.

## Adaptação candidata ao QA Geral Celular — marco 3

Base preservada: candidato da PR #499, `dc1da5d739a5a9fa31144c49185ab0878f199cbd`, já fixado para a rodada 56. Branch separada, sem substituir a rodada emitida. Reutiliza os cinco destinos e os componentes existentes. Nova opção de compilação `ATRIO_QA_CELULAR_NAVIGATION=1` desligada por padrão; requer QA Geral remoto funcional, rodada explícita, sem modo fictício, fixture, piloto local ou push. Em execução, exige a identidade existente da rodada (pacote, projeto/App ID, host e TLS), build qaGeral remoto e debug. A opção local anterior permanece inalterada.

Chat mantém conversationsQa; Loja remota exige QaShopAccess e configuração confirmada; Canais mantém o critério do feed/retirada do fórum e as regras existentes. Início e Perfil preservam as rotas existentes. Não há comércio real, liberação de Conversas, mudança de regras, publicação, assinatura ou nova numeração nesta etapa. O APK 56 e seu SHA protegido não devem ser reutilizados para entrega de uma árvore diferente. Uma futura rodada deve receber versionCode superior ao último emitido após revalidação e autorização da entrega.

Testes acrescentados: matriz de 80 combinações do novo predicado, oito combinações da Loja e ordem com/sem Loja. O marco de integração funcional ainda exige validar retorno da publicação, avisos, revogação de acesso, troca de UID e regressões Perfil V4, em ambiente QA. Reversão: opção desligada ou abandono da branch; nenhum estado externo é alterado por esta implementação.

## Marco 4 — integração das rotas e publicação (candidata)

Sobre `f0c08c68fa63ed989bbe106321617d08f2c7a844`, seleção efetiva de Loja/Canais derivada da disponibilidade atual, sem intervalo visual apontando para destino revogado; estado salvo inválido é limpo. O holder de rascunhos é recriado por UID, preservando a navegação na mesma sessão e evitando reutilizar estado de outra conta. Chat mantém o predicado e consumo autenticado de avisos; editor mantém retorno ao Início, proteção durante envio e preparação de anexo e reconciliação de publicação; Perfil V4 não é editado. Nenhuma alteração de regras, permissões, identidade, workflows, versão ou rota protegida.

Testes unitários acrescentados para seleção válida/revogação/restauração; suíte de emulador existente ampliada para retirar o feed sintético enquanto Canais está aberto e conferir retorno ao Início, restauração sem reabertura automática e continuidade do editor. A mudança de configuração nesse teste é exclusivamente no Firebase Emulator local já previsto na suíte. Validação integrada Android ainda necessária: a rota CI existente aceita apenas a branch histórica com base main; não alterar seus gates para executar este candidato. A compilação e execução em emulador não estão comprovadas nesta etapa. Manter marco 4 pendente até evidência funcional, sem confundir os testes de lógica com integração real.
