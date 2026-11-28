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
