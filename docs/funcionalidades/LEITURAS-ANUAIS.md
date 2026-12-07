# Cobertura anual das leituras no Átrio

Escopo: 2026 e 2027 civis, contra a edição brasileira já usada pelo calendário
do aplicativo. O pipeline começa pelo validador local; não há textos de produção
nesta entrega. O piloto existente, com sete datas de referências, permanece intacto.

O lote editorial autorizado, em JSON UTF-8, deve conter:
- `schema` (1), `ano`, `edicao`, `fonte` (URL HTTPS) e `autorizacao` (uma
  referência publicável à licença, nunca o contrato nem credenciais).
- `dias`: uma entrada por data civil, com `data` (ISO), `celebracao` (título
  principal exato do calendário brasileiro), `principal` (ID do formulário
  principal) e `formularios`.
- Cada formulário tem `id`, `nome`, `primeira` e `segunda`. Uma leitura tem
  `referencia` e `texto`; `segunda: null` indica que o formulário não tem
  Segunda Leitura, não que seu texto está faltando. Formulários diferentes
  da mesma data não devem misturar textos. A seleção de casos especiais,
  como as missas de Natal e a Vigília Pascal, exige revisão editorial.
  O formato cobre as duas seções a exibir no painel, não todas as
  proclamações de celebrações com uma ordem excepcional.

Execute `python3 scripts/validar_leituras_liturgicas.py 2026 /caminho/lote-2026.json`
e faça o mesmo para 2027. O validador rejeita data ausente ou duplicada,
celebração divergente, formulário principal inexistente e leitura só com
referência. Um lote estruturalmente válido não prova que o texto está
integral ou foi licenciado; isso exige conferência com a edição autorizada.

Antes de expor as leituras no painel:
1. Verificar edição, licença, critérios de armazenamento/distribuição e
   abrangência da fonte. A página pública não é licença de reprodução.
2. Validar ambos os lotes contra as 730 datas e revisar precedências e
   formulários especiais. Não apresentar uma edição diferente como CNBB.
3. Integrar à Liturgia do Dia, mostrando Primeira e Segunda (quando houver)
   com texto integral e sem Salmo/Evangelho no painel. Se não houver lote
   válido, sinalizar indisponibilidade e apontar a fonte oficial.
4. Validar no emulador dois textos, somente um texto, troca de data,
   falta de conteúdo, rolagem com fonte ampliada e retorno ao feed.

## Auditoria das fontes livres

- A [Bíblia Portuguesa Mundial](https://ebible.org/porbrbsl/copyright.htm)
  é publicada pelo eBible.org em domínio público. A própria fonte ainda a
  identifica como tradução em revisão. Não usá-la sob o rótulo CNBB.
- [Ambo](https://github.com/igorlaguiar/ambo-liturgical-calendars/tree/f6703af0199485f98a094905a26c703e6e35e093)
  oferece referências sem os textos sob licença MIT. A edição brasileira
  da forma ordinária dessa revisão foi comparada ao calendário do Átrio:
  365 datas coincidem em cada ano. Três títulos diferem na grafia ou
  extensão e exigem conferência editorial. Ambos os Sábados Santos trazem
  o conjunto da Vigília Pascal, não uma Primeira/Segunda Leitura comum.
- Foram identificadas 142 ocorrências de referências a partes de versículos
  ou com alternativas entre os campos de Primeira e Segunda Leitura comuns.
  Recortes, variantes de numeração e formulários especiais exigem revisão
  antes de gerar textos; não substituir um trecho parcial pelo versículo
  inteiro nem presumir que todos os casos da fonte estão corretos.

Não há textos redistribuídos neste rascunho. Antes da importação, definir
qual tradução será apresentada e validar a edição escolhida e os recortes.

## Preparação do painel e do corpus BPM

O painel só ativa o texto integral quando encontra o índice de ano e o
catálogo compartilhado em `app/src/main/assets/leituras/`, com a edição
`Bíblia Portuguesa Mundial` (esquema 2, descrito abaixo).
Confere o ano completo, o título da celebração principal, e escolhe o
formulário do dia sem misturar variantes. Essa visualização mostra apenas
Primeira e Segunda Leitura, quando houver, mais a identificação da edição.
Sem lote, mantém o piloto anterior. Não há lote disponível no app nesta revisão.

`scripts/auditar_recortes_bpm.py` prepara uma lista de candidatos e outra de
revisão. Ele trabalha com o VPL do eBible.org, conferido pelo SHA-256 definido
no código, e com JSON local da edição brasileira do Ambo (forma ordinária).
O arquivo candidato é identificado como não publicável e não é um lote do app.
Não substitui recortes por versículos inteiros e não adivinha variantes.

Resultado da primeira extração:
- **2026:** 273 datas candidatas, 92 em revisão.
- **2027:** 259 datas candidatas, 106 em revisão.

O rascunho ainda não atesta o conteúdo integral. Antes de montar os lotes,
reconciliar as variantes de numeração, limites de versículos parciais,
formulários de Vigília, abreviações e discrepâncias com a celebração local;
revisar também as datas candidatas e documentar a edição e a procedência.

### Segunda conferência de referências

Conferência pontual, sem substituir o texto da BPM por outro. Após as
correspondências abaixo, a extração local contém **283 datas candidatas em
2026** e **266 em 2027**. **82 e 99**, respectivamente, continuam em revisão.
As datas candidatas ainda não constituem um lote pronto para o app.

- Quarta-feira de Cinzas: [CNBB](https://www.cnbb.org.br/quarta-feira-de-cinzas-da-quaresma/)
  confirma Jl 2,12–18 e 2Cor 5,20–6,2; a mesma numeração foi conferida na BPM.
- Outros deslocamentos confirmados pelos limites do trecho na BPM e pelas
  referências em [Isaías](https://bible.usccb.org/bible/readings/012526.cfm),
  [Oseias](https://bible.usccb.org/bible/hosea/14),
  [Zacarias](https://bible.usccb.org/bible/zechariah/2),
  [Gênesis](https://bible.usccb.org/bible/readings/070715.cfm),
  [Jonas](https://bible.usccb.org/bible/readings/100917.cfm) e
  [Romanos](https://bible.usccb.org/bible/romans/16). No caso de Romanos,
  o remapeamento cobre apenas a doxologia isolada, não 16,22–27.
  [Isaías 38](https://bible.usccb.org/bible/readings/071726.cfm) conserva
  a ordem litúrgica; [Filipenses 2](https://bible.usccb.org/bible/readings/110426.cfm)
  confirma a correção de uma abreviação digitada incorretamente.
- As variações de grafia de Batismo do Senhor são tratadas pelo par exato
  de títulos nas duas datas. Os [Mártires do Brasil](https://www.cnbb.org.br/missal-romano-calendario-proprio-dos-santos-brasil/)
  são reconciliados apenas em 03/10/2026; o título mostrado continua o do Átrio.
- O [Sábado Santo](https://www.cnbb.org.br/cardeal-orani-vigilia-pascal/)
  usa a **Vigília Pascal**, duas primeiras leituras da forma longa (Gn 1,1–2,2
  e Gn 22,1–18). O painel não deve sugerir que essas são as únicas
  proclamações da Vigília. A [Missa do Dia de Natal](https://www.cnbb.org.br/solenidade-do-natal-do-senhor-missa-do-dia-2/)
  foi conferida (Is 52,7–10 e Hb 1,1–6).
- [Nossa Senhora Aparecida](https://www.cnbb.org.br/solenidade-da-bem-aventurada-virgem-maria-da-conceicao-aparecida/)
  continua em revisão: é preciso confirmar a correspondência de Ester na
  edição escolhida e identificar exatamente as frações de Ap 12.

### Terceira conferência: frações e novas correspondências

Resultado atual: **293 candidatas e 72 datas em revisão em 2026**;
**277 candidatas e 88 datas em revisão em 2027**. Ainda são candidatos
locais, não textos publicados nem cobertura completa.

- Comparações para frações de Isaías:
  [Is 25,10a](https://bible.usccb.org/bible/readings/120226.cfm), também
  [na mesma leitura do Tempo Comum](https://bible.usccb.org/bible/readings/101523.cfm),
  e [Is 61,2a no Advento brasileiro](https://www.cnbb.org.br/terceiro-domingo-do-advento/).
  Para Is 61,2a prevaleceu o limite brasileiro: a página norte-americana do
  mesmo domingo exibe uma cláusula adicional. A regra local conserva só a
  porção da BPM correspondente ao recorte brasileiro.
- Em 2Sm 7,8b e 14a, os limites seguem a
  [leitura do quarto domingo do Advento](https://bible.usccb.org/bible/readings/122026.cfm)
  e a [missa da manhã de 24/12](https://bible.usccb.org/bible/readings/122416.cfm).
  Não combinar essa celebração com as missas de Natal.
- As duas ocorrências de [At 8,26–40](https://www.espacoliturgicocnbb.com.br/v1/?dia=2024-04-18&p=liturgiaDiaria&s=verDia)
  mantêm a referência litúrgica original, mas a edição da BPM não tem frase
  em At 8,37. O texto bíblico passa diretamente de 36 a 38, tal como na
  proclamação consultada; não se preenche o número com outra tradução.
- Foram conferidos limites em [Malaquias](https://bible.usccb.org/bible/readings/122326.cfm)
  (na BPM, Ml 3,23–24 da referência corresponde a Ml 4,5–6), na
  [Apresentação do Senhor](https://bible.usccb.org/bible/readings/020218.cfm),
  em [Joel 1–2](https://bible.usccb.org/es/bible/lecturas/100827.cfm) e
  [Joel 4](https://bible.usccb.org/bible/readings/100927.cfm) (capítulo 3 na BPM).
- Em Daniel, as regras pontuais seguem [Transfiguração](https://bible.usccb.org/bible/readings/080626.cfm),
  [Arcanjos](https://bible.usccb.org/bible/readings/092921.cfm),
  [Dn 12,1–3](https://bible.usccb.org/bible/readings/111427.cfm) e
  [Dn 3,14–20.91–92.95](https://bible.usccb.org/bible/readings/041019.cfm).
  O último trecho usa Daniel grego na BPM; isso não autoriza usar
  a mesma regra nos demais recortes de Daniel.

### Quarta conferência: frações complementares e formas alternativas

Extração local: **296 datas candidatas e 69 em revisão em 2026**;
**280 candidatas e 85 em revisão em 2027**. Não instalar esses arquivos
de trabalho como dados do app.

- Nos dois dias depois das Cinzas, Is 58,9a termina na resposta ao
  pedido de socorro; 9b começa na condição sobre remover a opressão.
  O limite foi conferido na proclamação de
  [sexta de 2026](https://www.vaticannews.va/pt/palavra-do-dia/2026/02/20.html)
  e [sábado de 2026](https://www.vaticannews.va/pt/palavra-do-dia/2026/02/21.html),
  e nas referências de [sexta de 2027](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-2-12)
  e [sábado de 2027](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-2-13).
  Os textos extraídos são exclusivamente da BPM.
- Em [Rm 5,12–19](https://www.liturgia.pt/liturgiadiaria/dia.php?data=2026-2-22),
  [Ef 1,3–14](https://bible.usccb.org/es/bible/lecturas/071121.cfm) e
  [Cl 3,12–21](https://www.cnbb.org.br/festa-da-sagrada-familia-5/),
  a forma longa e a breve ficam separadas no resultado local. A
  variante breve não é somada à longa nem contada como outra leitura.
  O formato de publicação ainda não foi alterado.

### Quinta conferência: Atos, Reis, Daniel grego e Romanos

**300 datas candidatas e 65 em revisão em 2026**; **285 candidatas e 80
em revisão em 2027**. A extração continua externa ao app.

- Nas duas ocorrências consecutivas de At 8,1, a primeira termina na
  anuência de Saulo; a seguinte começa no início da perseguição.
  Compare [2026, trecho a](https://www.vaticannews.va/pt/palavra-do-dia/2026/04/21.html)
  e [trecho b](https://www.vaticannews.va/pt/palavra-do-dia/2026/04/22.html),
  e [2027, trecho a](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-4-13)
  e [trecho b](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-4-14).
- No relato de Naamã, a leitura termina na profissão de fé e não inclui
  o convite para aceitar o presente. As referências brasileira e
  portuguesa rotulam a fração de modo diferente, mas usam o mesmo limite:
  [09/03/2026](https://www.vaticannews.va/pt/palavra-do-dia/2026/03/09.html)
  e [01/03/2027](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-3-1).
- Dn 3,25.34–43 usa Daniel grego e termina na glorificação do nome;
  a frase adicional em Dn 3,43 da BPM não faz parte da leitura.
  Referências: [2026](https://www.vaticannews.va/pt/palavra-do-dia/2026/03/10.html)
  e [2027](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-3-2).
- Na leitura de Rm 16,3–9.16.22–27, a proclamação
  [do mesmo sábado do ciclo anterior](https://www.vaticannews.va/pt/palavra-do-dia/2025/11/08.html)
  passa diretamente de 16,23 à doxologia. Para
  [06/11/2027](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-11-06),
  a extração conserva a ordem litúrgica e usa Rm 14,24–26 da BPM para a
  doxologia, sem inserir a saudação de 16,24 da BPM.

### Sexta conferência: novos limites e o que falta para publicar

**2026: 303 datas candidatas, 62 em revisão. 2027: 287 candidatas, 78
em revisão.** Total: 590 candidatas e 140 pendências. Nenhum lote foi
instalado no app. Candidata significa que a extração foi possível; o
resultado ainda precisa passar por revisão do calendário e dos textos.

- Sb 2,1a preserva só a introdução do discurso, antes do primeiro
  argumento dos ímpios; a fala recomeça no versículo 12.
  [2026](https://www.vaticannews.va/pt/palavra-do-dia/2026/03/20.html) ·
  [2027](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-3-12).
- Is 50,9a termina na pergunta sobre quem condenará o servo.
  [2026](https://www.vaticannews.va/pt/palavra-do-dia/2026/04/01.html) ·
  [2027](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-3-24).
- 1Pd 5,5b começa no chamado à humildade de todos, sem incluir a
  instrução anterior aos mais jovens.
  [Festa de São Marcos de 2026](https://www.vaticannews.va/pt/palavra-do-dia/2026/04/25.html).
- Em Ap 12,13a, a proclamação inclui as duas frases de sentido do
  versículo da BPM (a expulsão e a perseguição). Ap 12,16a termina no
  socorro da terra, antes da descrição de como ela engoliu o rio.
  A primeira leitura de Aparecida, Ester 5,1b–2; 7,2b–3, permanece na
  fila: a edição grega disponível narra o encontro com o rei de outra
  forma, e o convite à rainha tem um início diferente na versão
  hebraica. Não substituir nem juntar versões para simular o recorte.
  [Proclamação da Diocese de Franca](https://diocesefranca.org.br/compartilhar.php?id_conteudo=6087) ·
  [Referências da CNBB](https://www.cnbb.org.br/solenidade-da-bem-aventurada-virgem-maria-da-conceicao-aparecida/).

### Aparecida: usar a passagem correspondente da BPM

A CNBB indica Est 5,1b–2; 7,2b–3. A [proclamação da Diocese de Franca](https://diocesefranca.org.br/compartilhar.php?id_conteudo=6087)
permite identificar os limites sem exigir que a tradução coincida.
Na BPM, [Ester 5](https://ebible.org/porbrbsl/EST05.htm) e
[Ester 7](https://ebible.org/porbrbsl/EST07.htm), da tradição hebraica,
contêm a sequência pedida: a audiência, o cetro, a pergunta do rei e a
resposta de Ester. A versão grega presente na mesma edição conta a
audiência de outro modo; não é preciso misturar as duas.

O recorte de 5,1 começa nas vestes da rainha, sem a indicação temporal
anterior. Em 7,2 começa na fala do rei, sem introduzir a informação
sobre o banquete, e segue até o pedido de Ester em 7,3.
A regra exige 12 de outubro de 2026 ou de 2027 e a referência original exata.
Toda palavra exibida vem do corpus BPM fixado; a fonte litúrgica
serve apenas para decidir a referência e seus limites.

O auditor conseguiu extrair as duas leituras de Aparecida nos dois anos.
Saldo anual: **304 candidatas e 61 pendências em 2026**; **288 candidatas
e 77 pendências em 2027**. Essa correção não publica o calendário anual.

### Nova rodada: resolver a diferença de numeração na fonte

**2026: 317 candidatas e 48 datas pendentes. 2027: 315 candidatas e
50 datas pendentes.** A fila agora contém somente frações e formas
alternativas. O lote anual não foi gerado para o Android.

- Sirácida: as equivalências gregas aparecem no [Leccionário Ferial](https://www.liturgia.pt/leccionarios/lec_V.php),
  inclusive [Sir 2](https://www.liturgia.pt/liturgiadiaria/dia.php?data=2027-5-18),
  [Sir 17](https://www.liturgia.pt/liturgiadiaria/dia.php?data=2027-5-24)
  (a conversão começa em 17,24 na BPM), [Sir 35](https://www.liturgia.pt/liturgiadiaria/dia.php?data=2027-5-25)
  e [Sir 51](https://www.liturgia.pt/liturgiadiaria/dia.php?data=2027-5-29).
  Em [Sir 17,1–15](https://www.liturgia.pt/liturgiadiaria/dia.php?data=2027-5-22),
  5 e 9 estão vazios no corpus e não há um trecho autônomo a acrescentar
  na leitura consultada. Para a [Sagrada Família](https://www.cnbb.org.br/sagrada-familia-de-jesus-maria-e-jose/),
  usa-se a referência grega listada pela CNBB.
- Em [Daniel 6](https://www.liturgia.pt/liturgiadiaria/dia.php?data=2027-11-25),
  a diferença de um versículo foi confirmada pelos limites: encontro
  de Daniel em oração e livramento da cova. O mesmo deslocamento não
  se aplica aos capítulos 1, 2, 5 e 7. Em
  [Dn 9,4b–10](https://www.vaticannews.va/pt/palavra-do-dia/2026/03/02.html)
  exclui-se a introdução narrativa; a última frase da proclamação é
  o v.10 na BPM, não o 11. [Susana](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-3-15)
  usa Daniel grego, em formas longa e breve distintas, esta desde a
  condenação. [Ester C](https://www.vaticannews.va/en/word-of-the-day/2026/02/26.html)
  corresponde a Est grego 4,29.31–33.40–42 na BPM; é a oração quaresmal,
  não o trecho de Aparecida. Em Tobias, foram confirmados
  [2,9–14](https://www.liturgia.pt/liturgiadiaria/dia.php?data=2027-6-1)
  e [12,1.5–15.20](https://www.vaticannews.va/pt/palavra-do-dia/2023/06/10.html).
- Em 22/08/2026, o calendário do Átrio marca a memória da
  [Bem-aventurada Virgem Maria Rainha](https://www.vaticannews.va/pt/palavra-do-dia/2026/08/22.html).
  A leitura da memória é Is 9,1–6, correspondente a Is 9,2–7 na BPM.
  Conservam-se no relatório de auditoria as referências do insumo
  ferial, do formulário selecionado e da BPM.
- Recortes conferidos para [Epifania](https://www.vaticannews.va/pt/palavra-do-dia/2026/01/04.html),
  [Madalena](https://www.vaticannews.va/pt/palavra-do-dia/2026/07/22.html),
  [Exaltação da Cruz](https://www.vaticannews.va/en/word-of-the-day/2026/09/14.html)
  e [Latrão](https://www.vaticannews.va/pt/palavra-do-dia/2026/11/09.html).
  Em Ct 3,4 o rótulo de fração difere: seguiu-se o limite da
  proclamação brasileira, no encontro, sem o retorno à casa.

### Correspondência de frases e reutilização entre anos

**2026: 339 candidatas e 26 datas em revisão; 2027: 321 candidatas e 44
em revisão.** As regras só reaproveitam recortes quando a referência
e o formulário do dia foram identificados. Não replicar 2027 em 2028:
o calendário e os ciclos determinam a data; o texto de uma passagem
conferida pode ser reaproveitado quando a mesma passagem voltar.

- [São José](https://www.vaticannews.va/pt/palavra-do-dia/2026/03/19.html),
  [Páscoa](https://www.vaticannews.va/pt/palavra-do-dia/2026/04/05.html),
  [Pentecostes](https://www.vaticannews.va/pt/palavra-do-dia/2026/05/24.html)
  e [São Barnabé](https://www.vaticannews.va/pt/palavra-do-dia/2026/06/11.html)
  têm os mesmos recortes no formulário correspondente dos dois anos.
- As proclamações brasileiras de [Samuel em janeiro](https://www.vaticannews.va/pt/palavra-do-dia/2026/01/16.html),
  [Davi e a arca](https://www.vaticannews.va/pt/palavra-do-dia/2026/01/27.html),
  [Davi e Urias](https://www.vaticannews.va/pt/palavra-do-dia/2026/01/30.html),
  [Natã](https://www.vaticannews.va/pt/palavra-do-dia/2026/01/31.html) e
  [Absalão](https://www.vaticannews.va/pt/palavra-do-dia/2026/02/03.html)
  foram comparadas por cláusula. Em 2Sm 18–19, o final sobre o luto
  termina em 19,2 na BPM, não em 19,3.
- [Segundo domingo da Quaresma](https://www.vaticannews.va/pt/palavra-do-dia/2026/03/01.html),
  [unção de Davi](https://www.vaticannews.va/pt/palavra-do-dia/2026/03/15.html) e
  [quarto domingo da Páscoa](https://www.vaticannews.va/pt/palavra-do-dia/2026/04/26.html)
  foram conferidos na proclamação. O [final de Gn 37](https://www.vaticannews.va/pt/palavra-do-dia/2026/03/06.html)
  inclui José sendo levado ao Egito, no mesmo v.28 da BPM. Em
  [At 12–13](https://www.vaticannews.va/pt/palavra-do-dia/2026/04/29.html),
  o fecho menciona João como ajudante, mesmo com a fração 5a na referência.
- Conservados início e fim de [Atos em 22/05](https://www.vaticannews.va/pt/palavra-do-dia/2026/05/22.html),
  [Judas](https://www.vaticannews.va/pt/palavra-do-dia/2026/05/30.html),
  [Trindade](https://www.vaticannews.va/pt/palavra-do-dia/2026/05/31.html),
  [2Pd 3](https://www.vaticannews.va/pt/palavra-do-dia/2026/06/02.html),
  [Êxodo 19](https://www.vaticannews.va/pt/palavra-do-dia/2026/06/14.html),
  [2Rs 17](https://www.vaticannews.va/pt/palavra-do-dia/2026/06/22.html),
  [2Rs 19](https://www.vaticannews.va/pt/palavra-do-dia/2026/06/23.html) e
  [2Rs 4](https://www.vaticannews.va/pt/palavra-do-dia/2026/06/28.html).
- Em [Dt 8,14b](https://www.vaticannews.va/pt/palavra-do-dia/2026/06/04.html),
  o comando da proclamação é não esquecer o Senhor. Na BPM, o verbo está
  subordinado à advertência anterior, no versículo 11. Recortar só
  a parte numérica pode inverter o sentido; mantido em revisão.

### Revisão do segundo semestre

**2026: 363 candidatas e 2 datas em revisão; 2027: 327 candidatas e 38
em revisão.** Candidatas ainda não equivalem a lotes publicados.

- Em [Os 2](https://www.vaticannews.va/pt/palavra-do-dia/2026/07/06.html),
  o início da proclamação corresponde a 2,14 da BPM, e as promessas finais
  a 2,19–20. [Os 11 ferial](https://www.vaticannews.va/pt/palavra-do-dia/2026/07/09.html)
  e [Sagrado Coração em 2027](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-6-4)
  compartilham a cláusula da compaixão, mas só o ferial inclui o v.2.
- Em [15/08/2026](https://carmosaodomingos.com.br/liturgia?data=2026-08-15&mes=2026-08),
  permanece o sábado ferial. A [Assunção de 16/08/2026](https://www.diocesedejiparana.org.br/noticias-det.php?cod=6306)
  e a de 15/08/2027 usam a missa do dia, não a vigília; o texto da Diocese
  omite Ap 12,2 embora a referência impressa abranja o versículo.
- Para Nossa Senhora das Dores, [a CNBB confirma Hb 5,7–9 em 2026](https://www.cnbb.org.br/junto-a-cruz-com-maria/).
  O recorte próprio é aplicado às duas datas identificadas no calendário,
  sem propagar a substituição de uma leitura ferial para outras memórias.
- Na [Natividade de Maria](https://www.vaticannews.va/pt/palavra-do-dia/2026/09/08.html)
  e no [Advento de 2027](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-12-19),
  Mq 5 começa em Belém na BPM (v.2) e termina na declaração de paz (v.5a).
  A [profecia de Balaão](https://www.vaticannews.va/pt/palavra-do-dia/2026/12/14.html)
  termina no cetro, e [Is 45](https://www.vaticannews.va/pt/palavra-do-dia/2026/12/16.html)
  começa na declaração da unicidade do Senhor, não no início do v.6.
- [Is 63–64](https://www.vaticannews.va/pt/palavra-do-dia/2026/11/29.html)
  requer os versículos BPM 64,1 e 64,3–8; não termina antes da imagem
  do oleiro. Em [1Ts 1,5b](https://www.vaticannews.va/pt/palavra-do-dia/2026/10/18.html)
  e [1Ts 1,5c](https://www.vaticannews.va/pt/palavra-do-dia/2026/10/25.html),
  só a segunda leitura posterior inclui a frase sobre o procedimento dos
  pregadores.
- Em [Ap 21,9b](https://www.vaticannews.va/pt/palavra-do-dia/2026/08/24.html),
  a proclamação reintroduz o anjo sem a descrição antecedente da BPM.
  Mantido em revisão para não acrescentar essa descrição ao recorte
  ou formar uma frase de atribuição que não existe na BPM.

### Catálogo offline compartilhado (esquema 2)

Os lotes editoriais de trabalho continuam legíveis por ano e são validados
pelo esquema 1. Depois da aprovação editorial dos dois anos,
`scripts/empacotar_leituras_bpm.py` valida a cobertura contra os dois TSV
e gera `leituras/catalogo.json` e dois índices `2026.json` e `2027.json`.
Cada texto integral tem uma única entrada no catálogo, identificada pelo
SHA-256 do texto exato em UTF-8, sem arredondar frações ou normalizar sinais.
O índice mantém por ano, data, formulário e papel a referência e a chave
do recorte. Formas diferentes ficam identificadas no índice ainda que
compartilhem algum texto. A segunda leitura ausente continua sendo `null`.

O empacotador rejeita lotes incompletos, edições diferentes, referências
soltas, texto na posição de uma chave e recortes órfãos. O Android carrega
dois arquivos locais, confere a identidade do texto e recusa o lote inválido.
O piloto de referências continua disponível quando não há lote anual.
Não usar arquivos de candidatos nem fixtures como fonte dos assets.

### Primeiras revisões de 2027

**2027: 337 candidatas e 28 datas em revisão.** Em
[17/01](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-1-17),
1Sm começa com Samuel deitado no templo, e a segunda começa com o corpo
para o Senhor e pula a pergunta seguinte de 1Cor 6,15. Em
[09/02](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-2-9),
o recorte termina na criação dos céus e da terra, sem a cláusula
seguinte. No [II domingo da Quaresma](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-2-21),
Gn 22 pula a amarração e Rm 8 começa na pergunta sobre Deus estar
conosco. Em [11/04](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-4-11),
1Jo termina no aperfeiçoamento do amor de Deus.

Nos feriais de [30/06](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-6-30)
a [13/07](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-7-13),
os limites foram conferidos por ação narrativa: o filho de Agar chega
a ser arqueiro; Jacó para na casa de Deus; José volta a falar com os
irmãos sem incluir a prisão de Simeão em Gn 42,24; Gn 50 termina na
morte de José e Êx 2 na chegada à terra de Midiã, antes do poço.

### Conferência dos feriais e do Domingo XXI de 2027

**2027: 361 candidatas e 4 datas em revisão.** As comparações usaram os
limites de frase, não só a numeração. Nesse lote:
- [Eclesiástico em 26/05](https://carmosaodomingos.com.br/liturgia?data=2027-05-26&mes=2027-05)
  usa a oração equivalente de Eclo 36,1–2.5–6.11–17 na BPM. Em
  [Tobias 3](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-6-2),
  o recorte termina o primeiro bloco antes da oração de Sara e termina
  o último no envio de Rafael; não inclui as instruções de cura.
- [Js 24 e Ef 5](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-8-22)
  seguem o Domingo XXI, que tem precedência sobre a memória de Nossa Senhora
  Rainha em 2027. A segunda leitura segue [o texto integral proclamado no Brasil](https://www.liriocatolico.com.br/liturgia_diaria/dia/27/8/22/);
  não se importa a alternativa abreviada de outro formulário nacional.
- O formulário de [Santa Rosa de Lima](https://www.liriocatolico.com.br/liturgia_diaria/dia/27/8/23/)
  é o brasileiro, não o ferial português. O de [São Lucas](https://www.vaticannews.va/pt/palavra-do-dia/2025/10/18.html)
  termina no anúncio ouvido por todas as nações, antes da referência ao leão.
- [Zacarias 2](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-9-25)
  usa 2,1–5.10–11a da BPM. [Malaquias 3](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-10-7)
  atravessa o capítulo 4 na BPM e termina na frase sobre a cura, antes dos
  bezerros. [Neemias 8](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-9-30)
  conserva a explicação dos levitas e omite a enumeração de nomes.

### Seis datas com diferença de tradição textual

O relatório estrito permanece com 724 datas candidatas e seis casos
diferentes da proclamação. A opção `--equivalentes-editoriais` produz
**730 candidatas**, marcando separadamente referência litúrgica,
referência BPM e observação editorial. O resultado continua a ser
material de revisão, não um lote publicado.

| Datas | Decisão proposta, usando exclusivamente a BPM |
|---|---|
| 04/06/2026 | [Corpus Christi](https://www.vaticannews.va/pt/palavra-do-dia/2026/06/04.html): a advertência negativa vem de Dt 8,11. Junta-se à identificação do Senhor e seus benefícios em 8,14–16 para conservar a proibição de esquecer sem acrescentar palavras de outra edição. |
| 24/08/2026 e 24/08/2027 | [São Bartolomeu](https://www.vaticannews.va/pt/palavra-do-dia/2026/08/24.html): usar a fala em Ap 21,9 e a visão até 21,14. A atribuição litúrgica resumida não existe com o mesmo recorte na BPM. |
| 31/05/2027 e 12/12/2027 | [Visitação](https://carmosaodomingos.com.br/liturgia?data=2027-05-31&mes=2027-05) e [III Advento](https://liturgia.pt/liturgiadiaria/dia.php?data=2027-12-12): usar Sf 3,14–17, que encerra no júbilo. A expressão de festa da proclamação não pode ser enxertada de 3,18, pois na BPM o v.18 inicia a frase sobre os aflitos. |
| 03/06/2027 | [Tobias](https://padrepauloricardo.org/liturgia/03-06-2027): conservar a hospedagem anunciada por Rafael, a chegada, o casamento e a oração. Na BPM o acolhimento na casa tem personagens e falas diferentes; não transferir as falas da outra tradução ao texto da BPM. |

### Lote integrado no rascunho

O pacote cobre 365 datas em cada ano. São 878 usos nos formulários,
682 recortes distintos e 196 repetições eliminadas. Em cada ano, o
formulário principal tem 70 segundas leituras. As seis equivalências
descritas acima têm nota e referência BPM dentro da própria leitura;
o Átrio não as apresenta como transcrição do Lecionário.

Para reproduzir a partir do Ambo fixado e do ZIP BPM em domínio público:

```bash
python3 scripts/gerar_catalogo_liturgico.py \
    --calendarios app/src/main/res/raw --ambo /caminho/referencias-ambo \
    --bpm /caminho/porbrbsl_vpl.zip --usar-equivalentes-documentados \
    --saida /caminho/pasta-nova
```

O gerador não aceita os candidatos de trabalho: carrega as fontes fixadas,
revalida todos os títulos e limites da auditoria, rejeita pendências,
e testa a reversão do catálogo antes de escrever. O resultado é
determinístico. Nada aqui altera assinatura, publicação ou versão do APK.
