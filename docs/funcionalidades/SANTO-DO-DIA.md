# Santo do Dia

Em Início (feed V2), o atalho circular com auréola fica imediatamente à esquerda do Mural. A região de toque tem 48 dp e é anunciada como “Abrir Santo do Dia”. A tela abre sobre o feed e preserva seu estado, o banner e a linha do botão Publicar. O Mural mantém o próprio indicador. Em dias sem ilustração específica, o vitral sazonal indica o tempo litúrgico sem atribuir um retrato genérico a um santo.

O calendário brasileiro do Átrio fornece a data, a celebração principal e as memórias facultativas. O dia acompanha o relógio civil do tema ao virar a data, voltar ao app ou mudar de fuso. O arquivo editorial não tem datas; contém notas e reflexões originais ligadas aos títulos do calendário. Cobre as solenidades, festas e memórias presentes nas edições 2026 e 2027. Dias comuns trazem a celebração principal e uma reflexão, sem inventar santos. Não há consulta à internet, push, backend ou dependência nova.

## Referências e critérios

- A agenda e os limites seguem [Calendário litúrgico e santos do Brasil](SANTORAL-BRASIL.md), incluindo o [Próprio do Brasil divulgado pela CNBB](https://www.cnbb.org.br/missal-romano-calendario-proprio-dos-santos-brasil/).
- O [Santo do Dia da Vatican News](https://www.vaticannews.va/pt/santo-do-dia.html) é referência biográfica, não fonte de datas para o app. A tradição é indicada quando os detalhes históricos são incertos. Nenhuma biografia ou imagem de terceiros é reproduzida. Exemplos: [São Francisco de Assis](https://www.vaticannews.va/pt/santo-do-dia/10/04.html) e [Santa Clara](https://www.vaticannews.va/pt/santo-do-dia/08/11.html).
- Em 5/6/2027, o gerador corrige o rótulo do dado Ambo: o sábado do Tempo Comum é a celebração principal enquanto as duas opções continuam facultativas; não se promove nenhuma das duas.
- A validação automatizada exige nota para cada solenidade, festa e memória dos dois anos, preserva a ordem do calendário e cobre a abertura, a troca de data e o retorno ao Início. Validação em aparelho físico e emissão de APK QA assinado não fazem parte deste PR.

## Vitrais V2

A tela usa as 276 artes da coleção V2 criada para o Átrio a partir do conceito visual de São Francisco de Assis. A arte principal e cada memória facultativa usam o mesmo título exato que o calendário local já devolve. Não existe um segundo calendário de imagens: uma celebração móvel ou transferida leva a sua arte junto, no dia que a edição local indicar. Dias sem arte correspondente mantêm o vitral do tempo litúrgico. Quando a coleção possui peças complementares de membros nomeados numa celebração coletiva, “Ver artes individuais do grupo” mostra essas peças sem modificar o calendário ou a precedência.

A arte é decorativa para o TalkBack, que anuncia o título de cada celebração e de cada membro individual. Nada é baixado durante o uso. O app carrega em segundo plano apenas as imagens da data e as do grupo quando aberto, e descarta a seleção visual anterior ao trocar de data. O APK não contém o ZIP ou o PDF do catálogo.

Para reproduzir o empacotamento, use `python3 scripts/gerar_vitrais_santo_dia.py /caminho/da-colecao-v2.zip` com Pillow 13.0.0 e libwebp 1.6.0. O gerador valida o SHA-256 da edição, o vínculo de cada ocorrência com o calendário publicado e o acesso às 276 peças. Usa WebP em 448 × 290 e pacotes pequenos com um índice de intervalos.

## Cobertura inicial do destaque devocional (2026–2027, histórico)

Nos 196 dias de 2026 e 198 dias de 2027 sem uma celebração com arte V2, o **Santo em destaque** aparece separado da **Liturgia do dia**. Ele não é uma memória obrigatória ou facultativa e não altera o calendário. Se já há uma celebração com imagem, inclusive facultativa, o destaque complementar não aparece.

A seleção acompanha o dia/mês da mesma data civil local. Das 394 ocorrências complementares, 60 reaproveitam uma arte V2 e 334 usam 168 vitrais novos, criados a partir da referência visual do São Francisco da V2. Os novos textos são sínteses factuais com reflexões originais e fontes individuais, sobretudo a série [Santo do Dia do Vatican News](https://www.vaticannews.va/pt/santo-do-dia.html). São ilustrações devocionais, não retratos históricos. O conteúdo funciona offline; abrir uma fonte é opcional.

Para empacotar os vitrais, use `python3 scripts/gerar_destaques_santo_dia.py /caminho/das/pranchas` com NumPy e Pillow. As 19 pranchas em grade 3 × 3 seguem a ordem das entradas N no índice, por dia/mês. O gerador rejeita grades ambíguas e arte repetida. Os testes verificam a cobertura dos 730 dias e preservação da liturgia.


## Santoral permanente

O Calendário Litúrgico e a tela Santo do Dia compartilham a mesma base. O arquivo `destaques.tsv` tem uma entrada por mês e dia (366 com 29/02). A história, a reflexão e o vitral são resolvidos sem depender do ano. As tabelas litúrgicas de 2026/2027 mantêm suas celebrações e datas; a tela evita duplicar uma memória já mostrada e distingue a devoção quando o destaque é diferente. Onde não há edição detalhada, o app usa o calendário temático calculado para o ano real, sem apresentar essa visão como edição oficial completa.

As 168 artes devocionais anteriores conservam seus IDs e pacotes. Os novos vitrais de 29/02 (Santo Augusto Chapdelaine) e 17/05 (São Pascoal Bailão) ficam no pacote adicional. Para regenerar a coleção, use as pranchas anteriores e os recortes `extra-02-29.png` e `extra-05-17.png`.
