# Padrão de interface do Átrio Android

## Estrutura
- O cabeçalho usa a superfície do tema litúrgico, uma marca única nos destinos principais,
  título e voltar nos fluxos internos. As ações existentes continuam em cada destino.
  Quando o espaço diminui ou a fonte aumenta, as ações passam à linha seguinte.
- As barras inferiores normal e de QA compartilham fundo e cores de seleção.
  Destinos, permissões e navegação de cada variante continuam independentes.
- Dourado é convite: nomes com ação real de abrir perfil e capítulos editoriais
  do Início, nunca data, contagem, nome estático, categoria da Loja ou conversa
  cujo toque abre o Chat. Comentários sem acesso ao perfil permanecem neutros.
- Botões principais, navegação, filtros e reações/salvos confirmados acompanham
  o tema litúrgico. Forma, posição, ícone e estado acessível não mudam. A cor
  não é a única evidência: há marca, indicador, preenchimento ou texto.
- `LiturgicalTheme` continua definindo a paleta do dia. `AtrioSemanticColors`
  usa `primary/onPrimary` para ação preenchida e
  `primaryContainer/onPrimaryContainer` para seleção. O Início mantém
  suas superfícies editoriais sem substituir as cores de interação.
  Os vitrais e os painéis não mudam. Avisos, erros e informações preservam
  seus papéis; o dourado de interação permanece reservado.
- A Liturgia usa Primeira Leitura, Segunda Leitura e Santo do Dia no post diário.
  Sem Segunda Leitura, informa a ausência e não abre um painel de substituição.
  Os rótulos das leituras são os mesmos no post, no painel diário e nos salvos.

## Aplicação nas outras abas
- Chat: nomes abrem conversas e ficam neutros. Filtro ativo recebe a cor do tema e
  marca de seleção, e Enviar usa a ação preenchida do tema. Contagem, horário e solicitação
  usam texto explícito; não foi criado atalho de perfil.
- Loja: categorias e variantes selecionadas usam a cor do tema e marca de seleção.
  Adicionar ao carrinho e Confirmar pedido de teste são ações principais.
  Preços e totais ficam neutros; esgotado, estoque incerto e alterações
  de preço continuam explícitos. Nenhum meio de pagamento é habilitado.
- Canais: títulos abrem canais, não perfis, e ficam neutros. Meu canal e
  Seguir canal usam a ação preenchida do tema. “Seguindo” aparece após confirmação; a ação
  secundária “Deixar de seguir” não tem o mesmo destaque.
- Perfil: Editar e Salvar usam a ação preenchida do tema. Nome próprio, configurações e metadados
  ficam neutros; selos, consentimento, privacidade e ações destrutivas preservam
  estilo e significado próprios. Nenhum destino ou autorização é alterado.

## Matriz dos temas
- Advento: roxo; Quaresma: roxo mais fechado; Tempo Comum: verde.
- Natal e Tempo Pascal: tons quentes próprios de cada tema. A ação preenchida
  ou a marca de seleção distingue o controle do atalho de leitura dourado.
- Tríduo e celebrações já marcadas em vermelho: tons do tema do dia, sem
  confundir ação preenchida com um aviso de erro. A aparência-base Átrio
  também conserva sua paleta.
- Testar todos os pares claro/escuro; documentar a troca Comum → Advento →
  Pentecostes com os mesmos controles, sem perder aba, filtro ou rascunho.
  As datas, leituras, precedências e exceções litúrgicas não mudam.

## Listas e falhas
- Feed editorial, Mural e catálogo da Loja: puxar para baixo dispara nova leitura.
  Não se acrescenta botão de recarga ao cabeçalho do Feed. A Loja conserva o botão
  que já existia como alternativa ao gesto, sem afetar carrinho ou pedidos.
- Feed, Mural, Loja, Canais e Notificações oferecem **Tentar novamente** diante de falhas
  recuperáveis. Use o componente de erro/ação compartilhado e alvo mínimo de 48 dp.
- Sem resultados, mostrar o vazio real; não sugerir falha. Durante busca/recarga,
  manter a indicação de carregamento; não apresentar atualização bem-sucedida antes
  de o leitor retornar. Mensagens de falha de carregamento têm anúncio não intrusivo.

## Aceite
- Conferir tema claro e escuro, largura de 300–320 dp e fonte a 200% nos pontos alterados.
  Exigir contraste de pelo menos 4,5:1 para texto e área acionável de 48 dp nos
  controles principais. Com leitor de tela, verificar o destino do nome tocável
  e os estados de seleção, curtida e salvo, também distinguíveis sem cor.
- Conferir navegação, retorno, perfil/configurações, publicação, busca, notificações,
  estados de erro e retomada, e a ordem dos capítulos litúrgicos.
- GitHub Actions: navegação/leituras e bots com Firestore emulado e dados fictícios.
  Um APK de teste ou êxito em emulador não equivale a publicação Android ou prova
  de acessibilidade em toda combinação de tela, conta e aparelho.
