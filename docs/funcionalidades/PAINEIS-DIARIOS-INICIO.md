# Balões e painéis diários no Início

O livro e a auréola exibem uma prévia quando há um parágrafo local longo o suficiente.
A prévia usa os três pontos literais e o painel mostra o parágrafo de origem. Na
Liturgia, a apresentação editorial é distinta das referências bíblicas e usa a
data civil e o título da celebração principal. A cobertura das referências não
muda. Sem apresentação, o atalho continua disponível, com o calendário e a CNBB
no painel. Santo do Dia não confunde destaque devocional com celebração litúrgica.

Os dois atalhos compartilham um painel modal de leitura com fundo visível,
cabeçalho fixo e rolagem própria. Fechar ou Voltar mantém a lista do Início
montada. Os balões cedem espaço aos controles em telas estreitas ou com fonte
ampliada. Mural, Publicar, banner e filtros mantêm seus comportamentos.

## QA e retorno seguro

- Usar QA Geral em emulador isolado. Na suíte de Navegação, comparar 6/12/2026
  (prévia e referências) e 7/12/2026 (sem prévia editorial e com link externo).
- Conferir as capturas do feed, dos painéis e da Liturgia sem referências; testar
  rolagem, retorno, TalkBack, fonte ampliada e visual claro e escuro.
- A validação em aparelho físico usa o próximo QA Geral autorizado.
- Para voltar ao visual anterior, reverter a PR: o calendário, catálogo de
  referências e conteúdo do Santo não são removidos.
