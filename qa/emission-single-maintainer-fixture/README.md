# Mantenedor único — prova de decisão com dados fictícios

Esta fixture separa aprovação humana de comprovação de consumo. Ela não assina,
não chama GitHub/Cloudflare, não emite APK e fica desativada por padrão.

O mantenedor continua responsável pela autorização humana. A futura etapa de
assinatura só poderia prosseguir se um verificador técnico confrontasse provas
autenticadas de um registro fora do D1, do checkpoint externo e da reserva local.
O modelo confere a mesma rodada, execução, tentativa, candidato e artefato em
todas as provas. Divergência, atraso, desatualização ou falta de confirmação
impede o resultado de prontidão. A janela de 300 s é apenas da fixture.

`SYNTHETIC_READY_ONLY` não concede autorização para assinar. Os registros são
entrados como já confiáveis de propósito: este módulo **não autentica** suas
origens, **não persiste** estado, **não emite** autorizações nem garante
independência. Não encaixe a fixture numa rota operacional.

Teste offline, sem dependências externas:

```sh
python3 -m unittest discover -s qa/emission-single-maintainer-fixture -p 'test_*.py' -v
```

## Decisão ainda pendente para o ambiente real

É necessário escolher e comprovar uma fonte externa que não possa ser reescrita
ou restaurada junto com o D1. Uma segunda tabela, uma cópia sob o mesmo controle
administrativo ou uma aprovação do próprio operador não é essa prova. Se a
ameaça incluir o comprometimento total do único mantenedor, esta proposta não
protege contra ele sem uma fronteira técnica externa efetiva e verificada.

Depois da escolha, demonstrar a fronteira, a autenticidade e unicidade do
consumo entre execuções independentes e a suspensão quando faltar evidência.
Revisar separadamente a configuração do ambiente de assinatura e suas
autorizações. Não há mudança de ambiente, permissões, app ou workflows aqui.
