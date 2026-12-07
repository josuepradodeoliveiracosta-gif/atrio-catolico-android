# Aprofundar no Feed Editorial

Implementação isolada sobre o Feed Editorial (#629), integrado à main.
A integração do Aprofundar exige os checks obrigatórios na nova base. A aba de Início mostra apenas os
metadados opcionais `depthRevision`/`depthMinutes`; nenhum texto complementar é consultado
ou incorporado ao cartão durante a listagem. A publicação e seus comentários permanecem
os mesmos. Com a flag ligada, Recentes inclui os posts de linha do tempo do próprio
autor, para que possa reencontrar e administrar seu complemento. Seguindo e o
feed sem a flag preservam as fontes anteriores. O leitor reaproveita o contêiner da Liturgia e não navega para outra tela.

## Contrato

- O complemento é um único `feed_posts/{postId}/extensions/depth`. Título e corpo em
  texto simples (100/6.000 caracteres); linha com `# ` vira subtítulo. Sem HTML ou links ativos.
- Criação, edição e retirada gravam o pai e o complemento no mesmo lote/transação.
  Edição só altera os campos do complemento, nunca o resumo, mídia ou destino.
- O documento auxiliar não pode ser listado. Uma leitura individual exige um post
  publicado e legível, conta autorizada e nenhum bloqueio entre autor e leitor.
  Desativação do recurso bloqueia o acesso, não apaga os dados.
- A leitura abre uma observação somente no painel selecionado, ignora dados não
  confirmados pelo servidor e revalida permissões durante a leitura. Não há armazenamento
  persistente próprio do texto; dados locais do SDK não são exibidos como confirmados.
- A denúncia guarda título, corpo e revisão verificados. A retirada por denúncia é
  atômica e recusa denúncias de revisões antigas; não apaga o post nem a conversa.

## QA e ativação

`app_config/community_feed.depthEnabled` é false/ausente por padrão e não é gravável
pelo app. A interface continua limitada à rota existente do Feed Editorial. Em QA a
flag é configurada apenas no projeto fictício e não requer alterar a configuração real.
`feed-depth.test.mjs` cobre rejeições e ciclo de vida no Firestore. A suíte focal de
navegação cobre editor, leitura, edição/retirada e capturas, além de prévia em 200%.
Antes de eventual produção: regras compatíveis primeiro, flag desligada, cliente
compatível, depois ativação autorizada. Para desativar, voltar a flag para false.
Sem deploy, merge, APK de distribuição ou teste em aparelho físico neste escopo.
