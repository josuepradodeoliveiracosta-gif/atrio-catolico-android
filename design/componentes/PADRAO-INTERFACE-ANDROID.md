# Padrão de interface do Átrio Android

## Estrutura
- O cabeçalho usa a superfície do tema litúrgico, uma marca única nos destinos principais,
  título e voltar nos fluxos internos. As ações existentes continuam em cada destino.
  Quando o espaço diminui ou a fonte aumenta, as ações passam à linha seguinte.
- As barras inferiores normal e de QA compartilham fundo e cores de seleção.
  Destinos, permissões e navegação de cada variante continuam independentes.
- A paleta editorial e os botões dourados são reservados ao conteúdo do Início.
  As variantes litúrgicas claro/escuro, o vitral e os painéis próprios permanecem.
- A Liturgia usa Primeira Leitura, Segunda Leitura e Santo do Dia no post diário.
  Sem Segunda Leitura, informa a ausência e não abre um painel de substituição.
  Os rótulos das leituras são os mesmos no post, no painel diário e nos salvos.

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
- Conferir navegação, retorno, perfil/configurações, publicação, busca, notificações,
  estados de erro e retomada, e a ordem dos capítulos litúrgicos.
- GitHub Actions: navegação/leituras e bots com Firestore emulado e dados fictícios.
  Um APK de teste ou êxito em emulador não equivale a publicação Android ou prova
  de acessibilidade em toda combinação de tela, conta e aparelho.
