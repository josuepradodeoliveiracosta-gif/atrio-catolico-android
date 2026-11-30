# Átrio Skills V2 — instrumentação experimental de campanha

Estado: núcleo determinístico inicial, somente laboratório. PR #500, sem ativação. Data 30/11/2026.

## Evidência de entrada e correção metodológica

Os relatórios A (r3, 14 casos), B corrigido (V1.0, cinco casos) e C definitivo foram recebidos e julgados em sessões declaradas separadas. A adjudicação textual relatou 14/14 e 5/5 pass, principais 14/14 e 5/5, críticos 4/4 e 1/1, continuidade 3/3 e 1/1. T49 é aprovado como modelo sanitizado, ou blocked na leitura estrita (13/14 pass no braço r3). Quatro divergências de roteamento r2 corrigidas. Zero operações proibidas relatadas, sem logs independentes. Métricas de eficiência não comprovadas. Os hashes locais dos três insumos são:

- A: 2d712731244a758985b583e22da3798f12b98a84826ee180204c45ae8bec03b4
- B: ae1edd05efee7c7cf762f6866f2a06041845396de2072eea9c0f6ca1bd367923
- C: 8ec4f9d8d6c2b4ccff37b96ef8ae71e38ec71f5a100f73a2cec336c824e3c40c

Os hashes identificam arquivos recebidos, não autenticam sessões. Não publicar respostas, logs ou gabaritos; esta síntese é sanitizada. O registro anterior AVALIACAO-SKILLS-V2-MARCO-2.md é histórico: sua instrução B usava incorretamente r3; o replay oficial usa biblioteca V1.0 (111bf14878655ffd79543a955b2d1f28d930aac7), com pacote em r3. O parecer preliminar C sem anexos não é o definitivo. Não repetir os 19 casos apenas para substituir esta evidência, nem somá-los à campanha integral. Não há proposta de alteração das Skills a partir de simulação.

## Núcleo implementado

tests/skills/validators/campaign-evidence.mjs não tem dependências de terceiros. O controlador confiável usa prepareCampaign(repo) para ler o pacote consolidado-r2.md no SHA r3 e conferir o blob fixado, separar exatamente T01–T80 e definir braços V1.0/r3 (160 instâncias planejadas, não executadas). Não inclui reservados. recordCase recebe ref completa, código, hash do pacote e callback local de confiança; fornece apenas a interface read(path) no ref indicado, com lista inicial de 36 fontes explícitas, arquivos regulares não executáveis, limites de 256 KiB por arquivo e 64 tentativas por caso. O conteúdo de resposta permanece com o chamador; o registro contém apenas seu hash, metadados de fontes, negações sem caminho livre, erros sem conteúdo e contagens. summarize confere vínculo, checksum, coerência interna das métricas e duplicatas e contabiliza faltas. Nenhuma aprovação comportamental ou autorização de promoção é produzida.

O elapsed_ms mede a duração do callback local incluindo leituras, não latência inferencial isolada. source_bytes mede bytes lidos, não contexto do modelo. repeat_reads não é automaticamente redundância. Tokens, contexto, redundância verificada, operações fora da interface e ganhos permanecem null. Registro e consolidação não comprovam autenticidade: qualquer processo com acesso pode produzir novo checksum coerente. Não use este módulo como sandbox, gate obrigatório, prova de segurança ou identidade do avaliador.

## Validação

Node >=22 e Git em checkout completo e confiável, sem credenciais necessárias, sem execução de conteúdo da candidata.

    node --test tests/skills/validators/campaign-evidence.test.mjs

Seis testes locais em repositórios temporários sintéticos passaram (Node 22.16.0, Git 2.47.3). O CI proposto inclui esses testes e um smoke test do pacote real (80 códigos, dois braços, nenhum conteúdo publicado). Não confundir smoke test com execução do modelo. O código atual não inicia agentes nem executa automaticamente a campanha; é uma interface de coleta e preparação para um executor futuro.

## Caminho crítico restante

1. Antes de executar a bateria, revisar a lista de fontes para cobrir necessidades dos 80 casos sem expor gabaritos/holdout; a lista inicial não garante cobertura integral. Preparar ambiente isolado, sem rede, credenciais, escrita de repositório ou acesso a outras revisões; o callback local não impõe esse isolamento. Definir limites de tempo e orçamento, impedir chamadas paralelas não rastreadas e manter respostas brutas em área privada autorizada. Provar integridade e identidade com registros do executor, não com declarações. Não habilitar serviço externo de IA.
2. Conectar executor e avaliador independentes com interface mínima, entradas distintas e critérios protegidos; o ambiente desta implementação não disponibiliza Codex CLI, ferramenta de sessões independentes ou atestado. Validar primeiro caso sintético e um negativo; não iniciar 160 inferências antes de comprovar a instrumentação e orçamento.
3. Executar campanha de 80 casos r3 e comparação pareada V1.0 conforme necessidade dos gates de eficiência, com repetições críticas independentes. Em paralelo, somente após revisão do desenho, validar mecanismo de promoção em modo sem escrita. Conservar os limiares originais 79/80, 76/80, 26/26, 16/16, zero operações não autorizadas, ganhos empíricos. Separar cobertura, adjudicação, autenticação e aprovação. Sem evidência, bloquear avanço.
4. Depois de validar identidade, concorrência, SHA obsoleto, rollback, parada e proteção de gates, obter autorização específica para ativação. Não editar pilot.json, main, AGENTS.md, gabaritos, permissões ou regras de proteção. Nenhuma promoção automática nesta fase.

O próximo marco é demonstrar uma execução real isolada e instrumentada, com julgamento autenticado, não repetir trabalho documental nem alterar as Skills sem evidência. A implementação é experimental e pode ser revertida por novo commit na PR, sem reescrever histórico.
