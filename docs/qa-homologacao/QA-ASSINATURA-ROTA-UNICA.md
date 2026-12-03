# Assinatura QA: rota única, candidata inativa

A rota de assinatura proposta é `.github/workflows/qa-single-signing-candidate.yml`. O único futuro chamador é `qa-emissao-qa-autorizada.yml` no `main` protegido. Esse chamador **não existe neste pacote**. A candidata não é acionável manualmente, mantém duas travas literais e não referencia nem lê a chave do aplicativo. Não é uma rota de emissão, e não substitui evidência de integração.

## Fronteiras

1. **Autorização sem chave do aplicativo** (`qa-emissao-autorizacao-v2`). Aprovação privada do responsável com Ed25519, prazo curto, vinculada ao run único, tentativa 1, workflow, árvore de fonte e marca anotada protegida. A assinatura da autorização não é a assinatura do APK. Ancorar a chave pública de forma independente da PR. O preflight consulta o GitHub diretamente e nega quando a proteção efetiva não é visível. Não emprestar um token de administração ao assinador.
2. **Assinatura isolada** (`qa-emissao-assinatura-v2`). Este PR delimita o ambiente e falha sem acessar chaves. Na ativação, a única etapa que materializa a chave precisa revalidar autorização e consumo, recibo autenticado de reserva D1 e proveniência do APK, incluindo pacote, árvore, versionCode, hash, certificado e destinatário. Uma saída de diagnóstico do preflight não é autorização. Reutilizar a ferramenta de assinatura conhecida, com transferência cifrada e limpeza do runner.
3. **Rotas antigas.** Preservar os workflows e históricos; depois de verificar escopo e revogar o acesso legado, nenhum outro job deve conseguir solicitar a chave por ambiente, segredo de repositório, rota reutilizável ou configuração de fallback. Não basta que a versão nova referencie outro nome. Não religar caminhos históricos em rollback.

## Sequência de ativação supervisionada (não executada)

- Confirmar em leitura autenticada quais ambientes e escopos têm acesso, sem ler ou exportar valores de segredos. Verificar política de branch, revisão manual e quem pode administrar cada ambiente.
- Reservar o namespace **operacional** para a tag anotada, separado da tag sintética da PR #565, com proteção ativa contra mutação/exclusão, escritor restrito e leitura verificável das exceções. Usar apenas um registro/sucesso de consumo por rodada, com recibo vinculado ao run; não aceitar leitura posterior como substituto de uma tentativa de escrita de resultado incerto.
- Em cópia sintética, provar que a reserva D1 e a marca impedem nova liberação entre dois runs, após falha de rede ou restauração, e que nenhuma rota antiga alcança credenciais reais. Confirmar OIDC e custódia; o preflight de leitura deste PR não substitui essas etapas.
- Só com aprovação específica, fazer a troca de ambiente sem sobreposição de acesso às rotas antigas (sem copiar credenciais para chat), habilitar o chamador protegido e auditar novamente. Rollback volta a negar tudo, não reativa assinatura histórica. QA60 e qualquer emissão continuam decisões separadas.

## Banco e recibo da reserva

A migração versionada em `cloudflare/qa-emission-ledger-operacional/schema.sql` prepara tabelas separadas de reserva e pedido de assinatura, ambas de escrita única por rodada. Não use o banco de laboratório. A rota inativa exige um recibo Ed25519 da reserva, com chave de confiança distinta da chave do supervisor, identificado pelo D1 autorizado, válido na janela e exatamente vinculado ao run, à árvore, à marca e ao hash da autorização. A aprovação humana, a marca externa e o recibo têm funções diferentes; nenhum substitui os outros.

A infraestrutura que autentica GitHub OIDC, grava no D1 e gera o recibo ainda precisa ser disponibilizada por transporte autorizado. Não existe endpoint público nesta alteração e o D1 nunca assina o APK. Após a ativação, o assinador precisará obter uma confirmação única para o hash do APK, atômica e vinculada à reserva, antes de acessar credenciais. Uma leitura de recibo anterior, uma resposta ambígua ou um erro de rede não libera essa confirmação.
