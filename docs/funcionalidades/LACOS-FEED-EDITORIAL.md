# Laços do Átrio — primeiro candidato (contagem de curtidas)

A tela editorial reutiliza os marcadores privados de FeedPostActions. O total do post e o estado da conta são distintos. O aplicativo nunca adivinha um total nem grava o documento agregado. Sem confirmação ou com o recurso desativado, mostra “—”.

- Fonte: `feed_post_actions/{uid}/items/{postId}`.
- Projeção privada de cada voto: `feed_posts/{postId}/like_projection/{uid}`; nenhum acesso de aplicativo.
- Total legível somente por quem pode abrir o post e não está bloqueado: `feed_posts/{postId}/metrics/engagement`.
- O gatilho recalcula da fonte atual em transação. Repetição, reordenação, concorrência e reimportação não somam o mesmo voto duas vezes. O total não é uma resposta síncrona do botão: demora até o processamento do evento.
- `app_config/community_feed.likeCountsReady` começa ausente ou falso; ausência do agregado só significa zero quando a reconciliação foi concluída e a flag está confirmada no servidor.

## Ordem de ativação (não executar automaticamente)

Aprovar separadamente o ambiente exato. Manter a flag desligada, publicar as regras e o gatilho, reconciliar o histórico com `importFeedLikes(db)` no processo administrativo daquele ambiente, verificar que a fila de eventos foi drenada e conferir os totais amostrados antes de habilitar a flag. A operação de reconciliação é repetível e não habilita a flag. Para desligar rapidamente a leitura do total, remover a flag (sem apagar os votos). Não usar dados reais no emulador.

Compartilhamento, reabertura de Salvos, Liturgia em Salvos, Atividade e “Rezei por você” não fazem parte deste primeiro candidato. Nenhum APK é emitido por este pull request.
