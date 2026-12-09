# Contador dos Laços no Spark: QA Geral
- Escopo: atrio-catolico-qa-general, sem Blaze, Cloud Functions, push, avisos de curtida ou piloto de oração. O modo só é consumido pela variante registrada do QA ou pelo emulador de navegação. QA76 não contém o lote novo.
- O aplicativo grava voto privado e incremento de mais ou menos um no mesmo lote. As regras exigem a transição do próprio voto e o delta correspondente, impedem total negativo e preservam privacidade, bloqueios e Salvos. O arquivo de regras de produção não foi modificado.
- O renderizador em firebase/qa-general/lacos-spark produz candidato **somente local**, incluindo a paridade de teste. Não publique o candidato do emulador diretamente. Compare e preserve as regras publicadas no QA; aplique apenas a diferença revisada e guarde a versão anterior para restauração.
- Use novo APK aprovado e assinado. Confirme que o gatilho antigo não está implantado e pause mutações administrativas de votos durante a reconciliação. Com sparkLikeWrites=freeze e likeCountsReady=false, faça prévia no QA com credencial administrativa por ADC:

      node firebase/qa-general/lacos-spark/backfill.cjs --project atrio-catolico-qa-general

  Só após revisar totais, limites de leitura e escrita e escopo, acrescente --apply QA-GERAL-SPARK para reconciliar. Repita a prévia até indicar zero diferenças. A operação não altera flags, contém limites para evitar varredura ilimitada e não apaga votos.
- Ligue sparkLikeWrites=atomic e likeCountsReady=true juntos só depois de revisar a reconciliação e o APK e realizar o ensaio com duas contas sintéticas. Versões legadas não conseguem votar no modo atômico; avise os testadores. Rollback: sparkLikeWrites=off e likeCountsReady=false juntos, sem apagar votos; reconcilie antes de reativar.
- Antes de ampliar, valide exclusão de conta (política de retenção/recontagem), reconexão e concorrência da mesma conta em aparelhos, e acompanhe a cota gratuita. O total usa duas gravações por mudança, além das leituras e validações.
