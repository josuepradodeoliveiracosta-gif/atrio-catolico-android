# Santo do Dia

Em Início (feed V2), o atalho circular com auréola fica imediatamente à esquerda do Mural. A região de toque tem 48 dp e é anunciada como “Abrir Santo do Dia”. A tela abre sobre o feed e preserva seu estado, o banner e a linha do botão Publicar. O Mural mantém o próprio indicador. A arte sazonal reaproveita os vitrais do app, sem atribuir um retrato genérico a um santo.

O calendário brasileiro do Átrio fornece a data, a celebração principal e as memórias facultativas. O dia acompanha o relógio civil do tema ao virar a data, voltar ao app ou mudar de fuso. O arquivo editorial não tem datas; contém notas e reflexões originais ligadas aos títulos do calendário. Cobre as solenidades, festas e memórias presentes nas edições 2026 e 2027. Dias comuns trazem a celebração principal e uma reflexão, sem inventar santos. Não há consulta à internet, push, backend ou dependência nova.

## Referências e critérios

- A agenda e os limites seguem [Calendário litúrgico e santos do Brasil](SANTORAL-BRASIL.md), incluindo o [Próprio do Brasil divulgado pela CNBB](https://www.cnbb.org.br/missal-romano-calendario-proprio-dos-santos-brasil/).
- O [Santo do Dia da Vatican News](https://www.vaticannews.va/pt/santo-do-dia.html) é referência biográfica, não fonte de datas para o app. A tradição é indicada quando os detalhes históricos são incertos. Nenhuma biografia ou imagem de terceiros é reproduzida. Exemplos: [São Francisco de Assis](https://www.vaticannews.va/pt/santo-do-dia/10/04.html) e [Santa Clara](https://www.vaticannews.va/pt/santo-do-dia/08/11.html).
- Em 5/6/2027, o gerador corrige o rótulo do dado Ambo: o sábado do Tempo Comum é a celebração principal enquanto as duas opções continuam facultativas; não se promove nenhuma das duas.
- A validação automatizada exige nota para cada solenidade, festa e memória dos dois anos, preserva a ordem do calendário e cobre a abertura, a troca de data e o retorno ao Início. Validação em aparelho físico e emissão de APK QA assinado não fazem parte deste PR.
