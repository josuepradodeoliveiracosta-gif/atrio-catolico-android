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

## Dados e rollback

`users/{uid}/private/daily_liturgy_feed`: apenas o último `epochDay`; não é um
histórico. Leitura individual e criação/avanço somente pelo dono elegível,
sem listas, retrocesso ou remoção pelo app. O Firestore arbitra concorrência;
o cliente não usa cache como autorização. A configuração
`app_config/community_feed.dailyLiturgyEnabled` fica desligada por padrão e é
independente dos aprofundamentos de autores. Desligar a flag não exclui
leituras, posts ou o marcador privado. Sem cron, serviço novo ou deploy.

## Base e testes

Integração de verificação carrega a revisão da Liturgia anual (#628) e o Feed
Editorial (#629) com Aprofundar (#630), sem integrar nenhuma dessas PRs em main.
A suíte focal cobre data, texto integral, fonte a 200%, saída e ausência de
novo post offline. Firebase Emulator cobre duas sessões concorrentes da
mesma conta, duas contas, autorização, avanço de data e desligamento.
