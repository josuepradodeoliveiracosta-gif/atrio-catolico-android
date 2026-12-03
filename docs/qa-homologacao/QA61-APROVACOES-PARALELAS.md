# QA61 privado: duas aprovações antes da janela de assinatura

- QA60 é histórico: houve 1 reserva e 0 confirmações. Não reaproveitar sua execução, tag ou permit.
- QA61 só aceita `main` protegida, ator original, tentativa 1 e dois pins não vazios que vinculam o commit da rota e a fonte do APK. Variáveis `ATRIO_QA61_ROUTE_SHA` e `ATRIO_QA61_SOURCE_SHA` não autorizam assinatura por si sós.
- Os ambientes de autorização e assinatura aguardam aprovação em paralelo. Verificar que ambos aguardam, preparar o permit curto do run e a política exata do Worker, depois aprovar os dois ambientes juntos. Não iniciar a janela enquanto o segundo ambiente estiver invisível.
- A autorização reserva uma única vez e publica apenas o recibo já assinado. O assinador aceita por ID apenas um recibo pequeno, da mesma execução, repositório e SHA. O consumidor ainda revalida a assinatura do recibo, a prova do supervisor, o marcador imutável, o hash do APK e a confirmação atômica antes de liberar os segredos de assinatura. A espera lê metadados, nunca repete uma operação de escrita.
- O download por ID fixa a extração na raiz esperada. Nenhum APK sem assinatura ou assinado sai em texto claro. A saída final permanece cifrada para o aparelho autorizado. Nenhum merge arma a rodada nem modifica o Worker ou a produção.
