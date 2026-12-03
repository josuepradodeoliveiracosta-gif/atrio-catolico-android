# Diagnóstico temporário de autenticação do laboratório

Base imutável: 72de9397df6c43e09a3f9decc86b5ac59dcdf2fe. Ensaio 46957625805: GET autorizado recebeu 403 em vez de 404. A reserva não foi criada; D1 preservado. Não há causa confirmada.

Esta variante copia as verificações da autenticação auditada, acrescenta marcadores internos fixos por etapa e janela máxima de 900 s. Não usa D1 nem permite POST (403 invariável). GET com identidade válida retorna 503 de propósito, com marcador privado AUTHENTICATED; GET rejeitado continua 403 genérico. Não registra tokens, claims, erros brutos, recibos, IDs ou valores da política. Logs privados temporários com invocation_logs=false, sem exportação ou traces. O workflow auditado fica inalterado na branch qa/emission-d1-lab; seu erro esperado neste modo não é homologação nem teste dos quatro controles POST. Não publicar como rota operacional.

Testes locais com Node 22.16.0, chaves sintéticas: cinco grupos aprovados, nenhum acesso ao D1. Comparar blobs com a execução local. Antes de implantar temporariamente: conferir SHA e estado bloqueado, remover binding D1 somente do Worker de laboratório e confirmar política/URL desativadas, confirmar leitura de telemetria restrita ao serviço. Ativar apenas com janela curta e identidade exata do fundador já conferida. Após um disparo, desativar URL, restaurar código auditado original blob 41416e7cf8f64bdff274684572d3c1a70c47c17f, D1 exclusivo e LAB_POLICY {}, desabilitar logs; confirmar integridade D1 e ausência da rodada. A expiração bloqueia autenticação mas não desativa URL automaticamente. Não repetir mutações às cegas. Correção futura exige evidência e revisão independente; sem merge, produção ou QA60.

Fonte: https://developers.cloudflare.com/workers/observability/logs/workers-logs/

## Regressão de compatibilidade — 02/12/2026

Run 47008395105: GET legítimo recusado com 403; marcador privado `jwks_fetch` na configuração de 2026-12-02 sem flags. Cloudflare documenta `fetch_redirect_error` como opt-in antes de 2026-12-22. A correção candidata é somente essa flag, preservando data, código, timeout, negação de redirecionamentos e workflow auditado. Antes/depois: mesmo blob diagnóstico 30e6479aca37dd8af91adfc90d4f6e43bacb8792, mesmo SHA lab 72de9397df6c43e09a3f9decc86b5ac59dcdf2fe, identidade, endpoint e asserção de autenticação; novo token/run obrigatórios. Resultado esperado: GET 503 e marcador AUTHENTICATED, sem binding D1 ou gravação. Se ainda negar, classificar pelo marcador, sem afrouxar checks. A flag aceita pela API não prova autenticação real. Restaurar módulo auditado com flag explícita, LAB_POLICY {}, binding exclusivo e URLs desativadas após o teste; rollback da flag disponível com política vazia. Ensaio completo de reserva/replay posterior, com revisão e autorização próprias para integração operacional.

Fonte: https://developers.cloudflare.com/changelog/post/2026-11-28-fetch-redirect-error/
