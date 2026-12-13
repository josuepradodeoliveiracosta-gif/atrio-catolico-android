# P5a — ensaio local multiprocesso do controle QA

Fixture somente local, posterior ao modelo P4 da PR #560 (`43bc4fd79edddd90c25886748b96e2434fd419bf`). Não é rota operacional nem uma nova execução do laboratório histórico. Não usa rede, dependências externas, credenciais, OIDC, serviços do Átrio, assinatura ou APK. Usa apenas identificadores `fixture-`, relógio determinístico e dois arquivos SQLite descartáveis.

## Executar

Da raiz do checkout (Python 3.11+ com `sqlite3` da biblioteca padrão), em ambiente de teste já isolado da rede:

```sh
python3 -m unittest discover -s qa/emission-supervision-process-fixture -p 'test_*.py' -v
```

A barreira libera dois processos distintos de sistema operacional, criados por `spawn`. Os testes conferem os PIDs, a conclusão dos processos e a quantidade de registros nos dois arquivos. Barreira e fila fazem apenas a coordenação e o retorno dos resultados; o estado de negócio é compartilhado exclusivamente pelos dois arquivos. A testemunha registra o consumo e a reivindicação com transações SQLite serializadas e chaves únicas; somente depois pode ocorrer uma gravação no ledger separado. A janela de 300 segundos é um parâmetro sintético, não uma política de produção. Confirmações no ensaio são dados fictícios, não provas assinadas.

A suíte cobre corrida pelo consumo com a mesma execução e com execuções distintas para uma rodada, disputa pela mesma confirmação, nova execução em processo distinto, indisponibilidade, confirmação divergente, expiração, relógio regressivo, erro de gravação, resultado incerto depois do commit e substituição do ledger mantendo a testemunha original. O cenário incerto simula perda da confirmação depois do commit; não injeta falhas de rede ou storage.

## O que não fica provado

O resultado é de **um único host**, com SQLite local e relógio de teste. Não comprova concorrência distribuída, serialização em D1/Workers, identidade de jobs, persistência após perda da testemunha, isolamento administrativo ou custódia de um registro real. A troca do ledger por um novo arquivo só preserva a proteção enquanto o arquivo da testemunha continua íntegro e disponível. Para avançar o P5 completo ainda faltam um ambiente sintético remoto autorizado, uma testemunha realmente independente e as evidências de identidade, persistência e falhas previstas no plano. P6 e P7 permanecem fora deste ensaio.
