# Início litúrgico compacto

Evolução visual da aba Início na rota do Feed 2.0 já isolada para QA. A navegação, a publicação, a busca, o bloqueio de contas e a paginação usam as rotas vigentes. Não há alteração de versão Android, publicação, regras, configuração remota, serviço, índice ou APK distribuído.

## Faixa de saudação

O calendário e a saudação existentes selecionam a faixa para Advento, Natal, Tempo Comum, Quaresma, Tríduo Pascal, Tempo Pascal e a aparência institucional (não é um tempo litúrgico). As exceções de mensagens da Semana Santa, a luminosidade conforme a hora e a progressão das velas do Advento foram preservadas. A preferência Mostrar boas-vindas continua valendo. Com largura ou fonte que não comportam as duas colunas, a arte fica acima, sem truncar a mensagem.

Os WebP `inicio_vitral_*` são exportações da arte gerada para os modelos de Início apresentados ao titular. Foram usados somente os quadros de arte, sem as saudações, sem nomes de exemplo e sem importar arte externa. As artes do Perfil V5 e suas dependências não foram modificadas.

## Feed

Recentes e Seguindo escolhem a origem. Só perguntas restringe ambas usando os índices versionados existentes; buscar e paginar continuam disponíveis. Atualizar tem botão anunciado e gesto de puxar, sem uma linha extra. O conteúdo do card abre a publicação; o autor e o canal continuam com destinos separados. O trecho de texto tem até três linhas e o detalhe mantém o texto integral. Não há nova ação social.

## Critérios de aceite

- Sete variantes com imagem própria, rótulo do calendário e mensagem, incluindo fonte ampliada e modo escuro.
- O alvo de toque do conteúdo, dos filtros, de Publicar e de Atualizar tem pelo menos 48 dp; os controles não dependem de cor ou gesto para serem reconhecidos.
- Em emulador fictício, testar Seguindo + Só perguntas, retorno ao feed e preservação do filtro. Verificar carregamento, vazio e falha sem ampliar acesso ao Firestore.
- O QA distribuído existente não muda. Um novo APK e a validação física com TalkBack são etapas separadas.
