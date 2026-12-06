# Calendário litúrgico e santos do Brasil

**Acesso:** Perfil → engrenagem → Aparência → Calendário litúrgico e santos. A tela abre no dia civil do aparelho, navega mês a mês e funciona offline. Cada data mostra a celebração principal; quando cabível, também distingue as memórias facultativas. Não acrescenta um santo a dias sem memória no calendário oficial nem substitui domingos, o Tríduo ou outras celebrações com precedência.

A edição embarcada contém **todos os dias de 2026 e 2027**. Fora desse intervalo, a tela oferece apenas as edições disponíveis e desativa o atalho Hoje. A paleta e o banner preservam o calendário temático atual. O mesmo relógio local dá a data às duas funções, sem alterar a precedência da celebração litúrgica nem reconfigurar o tema.

## Fontes e licença

- Datas, títulos e graus da [edição Ambo / rito romano, Brasil](https://github.com/igorlaguiar/ambo-liturgical-calendars/tree/af4a22a4014e9a46cadafc4c2ede4aa784f5a6f2/data/v1/ordinary/brazil), publicação independente baseada em romcal. A [licença MIT da edição](https://github.com/igorlaguiar/ambo-liturgical-calendars/blob/af4a22a4014e9a46cadafc4c2ede4aa784f5a6f2/LICENSE) e o aviso MIT do projeto [romcal](https://github.com/romcal/romcal/blob/51dfd74e39401e1271c268a8c441387707035642/LICENSE) acompanham os recursos. O repositório Ambo não identifica o SHA de romcal usado para calcular os dias; o segundo SHA fixa apenas o aviso de licença.
- Cotejo pontual com o [Próprio do Brasil divulgado pela CNBB](https://www.cnbb.org.br/missal-romano-calendario-proprio-dos-santos-brasil/). Inclui explicitamente São Mateus Moreira no título coletivo, quando a memória é celebrada.
- São João Henrique Newman incluído em 9 de outubro segundo o [decreto divulgado pela Santa Sé](https://press.vatican.va/content/salastampa/it/bollettino/pubblico/2026/02/03/0095.html), como memória facultativa, sem substituir a celebração principal.
- Não se trata do Martirológio Romano integral nem inclui calendários diocesanos, biografias, imagens, leituras ou orações. O cotejo integral com o Diretório impresso da CNBB 2027 não foi realizado; a base embarcada não deve ser descrita como uma edição oficial da CNBB.

## Atualização

`python3 scripts/gerar_calendario_santos.py /caminho/ambo /caminho/romcal` recria os dois TSVs e avisos a partir dos checkouts fixados acima, sem acessar a rede. Valide anos integrais, data civil, precedência e transição de meses antes de publicar nova edição. Para estender o intervalo, atualize os recursos, o seletor de anos e os testes juntos.
