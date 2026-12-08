# Laços do Átrio — Feed Editorial

A tela editorial reutiliza os marcadores privados de FeedPostActions. O total do post e o estado da conta são distintos. O aplicativo nunca adivinha um total nem grava o documento agregado. Sem confirmação ou com o recurso desativado, mostra “—”.

- Fonte: `feed_post_actions/{uid}/items/{postId}`.
- Projeção privada de cada voto: `feed_posts/{postId}/like_projection/{uid}`; nenhum acesso de aplicativo.
- Total legível somente por quem pode abrir o post e não está bloqueado: `feed_posts/{postId}/metrics/engagement`.
- O gatilho recalcula da fonte atual em transação. Repetição, reordenação, concorrência e reimportação não somam o mesmo voto duas vezes. O total não é uma resposta síncrona do botão: demora até o processamento do evento.
- `app_config/community_feed.likeCountsReady` começa ausente ou falso; ausência do agregado só significa zero quando a reconciliação foi concluída e a flag está confirmada no servidor.

## Ordem de ativação (não executar automaticamente)

Aprovar separadamente o ambiente exato. Manter a flag desligada, publicar as regras e o gatilho, reconciliar o histórico com `importFeedLikes(db)` no processo administrativo daquele ambiente, verificar que a fila de eventos foi drenada e conferir os totais amostrados antes de habilitar a flag. A operação de reconciliação é repetível e não habilita a flag. Para desligar rapidamente a leitura do total, remover a flag (sem apagar os votos). Não usar dados reais no emulador.

## Salvos, compartilhamento e Atividade

- Salvos do Feed Editorial reutilizam os marcadores privados. Abrir um item exige releitura confirmada do post. Liturgias salvas guardam a data no aparelho por conta e abrem o mesmo leitor, sem consumir nem reiniciar a exibição diária.
- O compartilhamento Android envia apenas o ID opaco em link da variante instalada. Não publica texto, não cria link web e não concede acesso. O destinatário precisa do aplicativo da mesma variante, sessão e permissão de leitura. Pedidos privados ou revogados ficam indisponíveis.
- `lacosActivityEnabled` controla os avisos de curtida na central existente. Avisos de curtidas, respostas e comentários são agrupados. Curtidas não disparam push.
- `lacosPrayerEnabled` controla o piloto de oração, separado do contador. O autor opta em cada post. Cada participante pode registrar uma vez. Só o autor recebe o aviso agrupado, sem placar público ou lista de participantes. Revisar retenção e limpeza pela rotina de exclusão antes de qualquer expansão de produção.
- Flags começam desligadas. Push, menções automáticas e avisos de seguidores permanecem fora desta entrega. Merge não ativa flags nem emite APK.

## Aceite integrado

O workflow focal dos Laços inicia Auth, Firestore e as Functions do app apenas no projeto local `demo-atrio-v11`. Duas sessões Android autenticadas observam o total real de 0 → 1 → 0, incluindo reabertura e reconexão. A navegação também despacha um VIEW externo no Android: o componente isolado valida somente o ID e o launcher continua com seu único filtro original.
