# Atalhos e painéis diários no Início

O livro (Liturgia do Dia) e a auréola (Santo do Dia) abrem os painéis diretamente.
O cabeçalho não exibe prévias em balões, inclusive no TalkBack. Os dois botões
mantêm nomes acessíveis e alvos de 48 dp. Mural, Publicar, banner e filtros
mantêm seus comportamentos, incluindo o indicador de nova pergunta.

Liturgia e Santo do Dia usam o mesmo balanço visual do Mural. Ele toca uma
vez por data civil no aparelho, quando o cabeçalho aparece no Início pela
primeira vez. Voltar de um painel ou reiniciar o app no mesmo dia não repete
o efeito. Se as animações do sistema estiverem desativadas, não há movimento.
Só o desenho se move: os alvos de toque, os rótulos e o sinal do Mural não mudam.

Os painéis têm fundo do feed visível, cabeçalho fixo e rolagem própria.
Fechar ou Voltar mantém a lista do Início montada e na mesma posição.
A apresentação editorial da Liturgia distingue-se das referências bíblicas e
continua no painel, com base na data civil e na celebração principal.
Quando não há referências, o calendário e o link da CNBB continuam disponíveis.
Santo do Dia não confunde destaque devocional com celebração litúrgica.

## QA e retorno seguro

- Na suíte de Navegação do QA Geral isolado, conferir o cabeçalho sem balões,
  os rótulos acessíveis e o funcionamento dos dois atalhos em 6/12/2026 e
  7/12/2026, inclusive o painel sem referências.
- Conferir retorno e posição do feed, tamanho da fonte, temas claro e escuro,
  ordem de foco e ativação dos atalhos por TalkBack, além de Mural e Publicar.
- Conferir que o balanço dos atalhos não repete no mesmo dia, reaparece no dia
  seguinte, preserva os alvos de 48 dp e não cria indicadores nos painéis diários.
- Validar em aparelho físico no próximo QA Geral autorizado.
- Para restaurar os balões, reverter a PR. Nenhum conteúdo diário é removido.
