# Auditoria das transições Android

Base revisada: `10a7163bc4f2d6dd3fb23303fd6ee8cc2a757f17`. Escopo: caminhos de entrada, principais destinos autenticados, fluxos aninhados e variante de demonstração. Não inclui mudanças em identidade, Firebase, armazenamento, publicação ou assinatura.

## Matriz de verificação

| Caminho | Verificação existente ou ampliada |
| --- | --- |
| Abertura → entrada | `StartupVideoGateUiTest`: conclusão do vídeo, recurso indisponível, retomada, Voltar sem avançar. |
| Boas-vindas → Entrar / Participação → cadastro → retorno | `WelcomeVitralUiTest`, `LoginLiturgicalBackdropUiTest`, `EmailVerificationAndroidUiTest`: seis datas, controles em fonte ampliada, teclado e verificação no Firebase Emulator conforme os cenários da suíte. |
| Início ↔ busca ↔ Perfil; Voltar no feed | `fiveTabsAndPublishReturnWithDraftInLocalQa`: reabrir busca a partir de outra aba e fechar pelo Voltar sem encerrar o app. |
| Início ↔ publicação / mural / Salvos / Santo / Liturgia | `AtrioNavigationPreviewEmulatorUiTest`: atalhos, retorno, rascunho, histórico, preservação da posição e painéis de leitura. |
| Chat ↔ lista / conversa; Loja ↔ produto / carrinho; Canais ↔ detalhes | `AtrioNavigationPreviewEmulatorUiTest`, `AtrioConversasNavegacaoEmulatorUiTest`: destinos principais e regressões cobertas nas suítes correspondentes. |
| Perfil, perfil público, notificações e telas administrativas | Suítes `profiles`, `interaction` e `bots`: fluxos existentes incluídos conforme configurações permitidas; revisão estática dos retornos das sobreposições na entrada principal. |
| Demonstração sem Firebase → pesquisa / discussão → Voltar | `ThreeBotsAndroidUiTest`: fecha a pesquisa, retira o filtro invisível e retorna do detalhe sem encerrar a tela. |

## Defeitos confirmados pelo fluxo do código anterior

1. O Voltar do sistema não tinha tratamento quando a busca no Início estava visível. Na demonstração, também não tratava o detalhe aberto.
2. A ação de busca de outra aba invertia o estado armazenado mesmo quando o campo não estava visível, podendo levar ao Início sem abrir a busca.
3. O texto da busca continuava influenciando a lista antiga e o cartão diário depois que o campo já estava fechado.

A correção limita o Voltar da busca à tela-base, preserva a prioridade dos destinos aninhados e ignora a consulta enquanto fechada. Não muda permissões, filtragem de quem pode ler dados nem a navegação de áreas não afetadas.

O CI da PR deve provar os cenários acima na medida em que cada suíte é executada. Não confundir cobertura automatizada com homologação física. Gestos preditivos, retomada em aparelhos reais e integrações externas com configuração restrita exigem validação separada; não use contas reais para completar a matriz.

O cenário de sistema optativo em `qa/transicoes-sistema-android` usa Android 35: apaga e reacende a tela do emulador, verifica que a busca continua aberta e realiza um gesto pela borda para fechá-la sem sair do Início. Não mede a animação preditiva nem simula um aparelho com senha. A suíte de avisos usa sinal sintético e toque na notificação em ambiente isolado; não testa a entrega real do FCM.
