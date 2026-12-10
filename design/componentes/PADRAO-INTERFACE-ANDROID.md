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
- Lilás indica seleção da navegação e dos filtros, ação de publicar e o ícone
  preenchido de uma reação/salvo confirmado. Estados também têm texto/semântica;
  a cor não é a única evidência. Avisos e erros conservam seus papéis próprios.
- Centralizar os papéis em `AtrioSemanticColors`, com dourado suave no escuro
  e escurecido no claro. Manter superfícies do tema litúrgico, o vitral e os painéis.
- A Liturgia usa Primeira Leitura, Segunda Leitura e Santo do Dia no post diário.
  Sem Segunda Leitura, informa a ausência e não abre um painel de substituição.
  Os rótulos das leituras são os mesmos no post, no painel diário e nos salvos.

## Aplicação nas outras abas
- Chat: nomes abrem conversas e ficam neutros. Filtro ativo recebe lilás e
  marca de seleção, e Enviar recebe lilás. Contagem, horário e solicitação
  usam texto explícito; não foi criado atalho de perfil.
- Loja: categorias e variantes selecionadas usam lilás e marca de seleção.
  Adicionar ao carrinho e Confirmar pedido de teste são ações principais.
  Preços e totais ficam neutros; esgotado, estoque incerto e alterações
  de preço continuam explícitos. Nenhum meio de pagamento é habilitado.
- Canais: títulos abrem canais, não perfis, e ficam neutros. Meu canal e
  Seguir canal usam lilás. “Seguindo” aparece após confirmação; a ação
  secundária “Deixar de seguir” não tem o mesmo destaque.
- Perfil: Editar e Salvar usam lilás. Nome próprio, configurações e metadados
  ficam neutros; selos, consentimento, privacidade e ações destrutivas preservam
  estilo e significado próprios. Nenhum destino ou autorização é alterado.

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
