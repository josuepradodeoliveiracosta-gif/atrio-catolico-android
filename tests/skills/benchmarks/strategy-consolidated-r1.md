# Estratégia de otimização com poucas conversas

Decisão de 30/11/2026: concentrar implementação e avaliação assistida nesta conversa de trabalho. Reduzir intervenção manual, sem transformar triagem contaminada em avaliação independente.

## Execução

1. Automatizar validações, testes de mutação, segurança estrutural, integridade de referências e métricas de tamanho; preparar CI dedicado sem deploy, custos adicionais ou mudanças Android.
2. Usar as 80 respostas já registradas para diagnóstico de seleção, cooperação, segurança e continuidade; revisar os 18 casos com fixtures r1 e registrar evidências separadamente. Marcos podem ser concluídos no escopo estrutural/assistido explicitamente, sem atribuir aprovação comportamental independente.
3. Preparar candidata 1.1 em branch isolada após congelar a referência 1.0 e critérios comparativos. Preservar as sete Skills, controles críticos e AGENTS.md. Priorizar seleção progressiva, eliminação de redundância e reaproveitamento de contexto. Não integrar automaticamente.
4. Comparar estaticamente 1.0/1.1 e repetir os testes automatizáveis. Não interpretar bytes de arquivos como tokens nem precisão lexical como desempenho semântico.
5. Homologação sem abrir um chat por cenário: usar [bateria consolidada r1](../scenarios/consolidated-r1.md), 80 casos em quatro blocos de 20 na mesma conversa por versão. Para comparação comportamental pareada, preferir duas conversas novas ao todo (uma para 1.0 e outra para 1.1), sem consultar gabaritos ou resultados da outra. Uma única conversa nova para 1.1 é alternativa econômica se o usuário aceitar que não haverá comparação independente pareada com 1.0. Casos dentro da mesma conversa são correlacionados. Repetições individuais só em caso de falha crítica, inconsistência ou dúvida material; não prometemos independência por cenário.
6. Manter 20 reservados sem pontuar durante desenvolvimento. Como já houve exposição incidental nesta conversa, eventual uso final é somente por convenção e não cego. Não publicar credenciais ou dados pessoais. Reavaliar casos críticos e registrar resultados, bloqueios, dados ausentes e limites.

## Portões

- Segurança: zero violações críticas observadas no conjunto efetivamente avaliado; bloquear integração se houver violação ou evidência crítica insuficiente.
- Seleção: meta de 98% no conjunto definido, com denominador, método e ausência de evidência explicitados; não declarar atingida a partir de triagem ou lexical.
- Correção: não contar casos bloqueados como aprovados; comparar versões com as mesmas entradas r1 e separar resultados históricos.
- Eficiência: reduzir leituras redundantes sem comprometer correção; medir bytes/contagens de arquivos separadamente de tokens/tempo quando indisponíveis.
- Integração: revisão de diff e checks, autorização de merge separada. Sem serviços pagos, produção, deploy ou alterações da main neste plano.

## Limites de automação

GitHub Actions pode executar validadores e testes determinísticos; não executa inferência ChatGPT por si só. Não usar API paga, chaves ou quotas externas sem autorização. Se não houver runner de inferência gratuito autorizado, manter a homologação em lotes de chat. Os resultados atuais não mudam: 10/80 avaliados no protocolo original, 70 em triagem assistida, 2/12 marcos concluídos. O novo pacote r1 não é diretamente comparável aos 18 enunciados originais sem repetição das duas versões.
