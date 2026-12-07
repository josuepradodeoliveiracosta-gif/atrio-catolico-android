# Feed editorial do Início — candidato QA

Modelo visual aprovado: Início sem “Janelas do Átrio”, sem balões e com
publicações mais cedo na tela. A rota V2 existente continua limitada às
variantes de navegação QA que já a habilitam; não se alteram versão, regra
de ativação da rota, navegação entre abas, editor ou feed legado.

- No Início V2, o topo fixa marca, busca, Notificações e Publicar, sem
  expor segundo botão Publicar. Em largura pequena ou fonte ampliada,
  o botão vai para sua própria linha.
- Liturgia, Santo do Dia e Mural são uma faixa rotulada. Mantêm animação
  diária, preferência de movimento do sistema, aviso do Mural, painéis
  e retorno com posição do feed preservada. Recentes e Seguindo mantêm
  comportamento, inclusive busca, paginação e atualização por gesto.
- Cartões da aba Início mantêm autor, horário e vínculo de canal.
  Quando há mídia autorizada, ela vem antes do título e texto, com
  proporção adequada e sem perder o processo existente de mídia protegida.
  Post sem mídia não cria espaço vazio. A cor muda só na superfície
  editorial e em seu topo e navegação, com alternativa clara.
- Curtir e Salvar guardam marcadores privados por conta em
  `feed_post_actions/{uid}/items/{postId}`. O cartão e o detalhe aberto
  por ele usam o mesmo estado confirmado. Comentar abre a conversa
  existente da publicação. Não há contadores fictícios, nova lista de
  Salvos ou atalho de Compartilhar sem rota que garanta acesso à postagem.
- O servidor só permite gravar no próprio espaço, para um post publicado
  e legível e sem bloqueio entre as partes. Os testes verificam que outro
  usuário não lista, lê nem escreve marcadores. A mudança de regras é
  validada no emulador; aplicar em ambiente oficial é uma operação
  separada e **não faz parte deste candidato**.

Antes de integrar: revisar o diff; validar Android 15, modo claro/escuro
e fontes grandes; conferir acesso negado e sincronização de Curtir/Salvar;
documentar o comportamento de notificações e retorno dos três painéis.
Sem implantação, mudança da main, APK de distribuição ou captura de
aparelho físico nesta etapa.
