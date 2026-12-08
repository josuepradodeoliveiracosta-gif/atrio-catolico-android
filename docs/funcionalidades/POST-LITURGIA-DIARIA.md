# Leituras do dia no Feed Editorial

Somente em Recentes, sem pesquisa ativa. Quando o leitor alcança a posição do
post, o app reserva a exibição antes de revelar o cartão, por transação do
Firestore. O estado da sessão é mantido no Início ao navegar por outras abas,
e se encerra quando a Activity sai de primeiro plano e recebe ON_STOP. Voltar
no mesmo dia não repete o post, mesmo que o painel nunca tenha sido aberto.
Uma troca de data usa a mesma data civil observada pela aba Liturgia. Se um
segundo aparelho já reservou, o outro não exibe. Se o app fechar durante a
confirmação, a reserva pode ter sido concluída sem o cartão aparecer: é
intencional preferir não duplicar. Sem rede confirmada, não se inicia nova
exibição; a aba Liturgia continua usando os assets offline normalmente.

## Conteúdo

O cartão é montado localmente com o calendário brasileiro existente e a missa
principal do catálogo anual da Bíblia Portuguesa Mundial. Usa trechos e
referências das leituras previstas; a seção de texto integral e as notas de
equivalência são as mesmas da Liturgia. Sem acesso ao catálogo validado (ou
sem data coberta) não insere cartão. Não grava posts de sistema, cópias do
texto, curtidas, comentários, notificações ou marcação pública.

## Cartão e painel editorial

Cada bloco mostra o tipo da leitura, o título editorial quando revisado, a
referência por extenso e uma prévia de até duas linhas. Títulos são opcionais,
associados à referência exata em um índice local separado; o lote inicial cobre
o fim de dezembro dos anos do catálogo e outras referências recorrentes.
Sem título revisado, conservam-se o tipo e a referência. O painel mantém os
mesmos cabeçalhos, textos e notas da edição e atalhos quando há duas leituras.
A estimativa no botão Aprofundar usa os textos integrais exibidos, não a prévia.

## Dados e rollback

`users/{uid}/private/daily_liturgy_feed`: apenas o último `epochDay`; não é um
histórico. Leitura individual e criação/avanço somente pelo dono elegível,
sem listas, retrocesso ou remoção pelo app. O Firestore arbitra concorrência;
o cliente não usa cache como autorização. A configuração
`app_config/community_feed.dailyLiturgyEnabled` fica desligada por padrão e é
independente dos aprofundamentos de autores. Desligar a flag não exclui
leituras, posts ou o marcador privado. Sem cron, serviço novo ou deploy.

## Base e testes

A Liturgia anual (#628) e o Feed Editorial (#629) estão na main. A PR do post
diário permanece separada e depende do Aprofundar (#630), ainda não integrado.
A suíte focal cobre data, texto integral, fonte a 200%, saída e ausência de
novo post offline. Firebase Emulator cobre duas sessões concorrentes da
mesma conta, duas contas, autorização, avanço de data e desligamento.
