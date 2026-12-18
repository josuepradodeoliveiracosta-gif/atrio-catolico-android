<div align="center">

# Átrio Católico

**Liturgia diária e vida em comunidade no Android**

Kotlin · Java · Jetpack Compose · Firebase Authentication · Cloud Firestore

[Arquitetura](docs/arquitetura/MAPA-REPOSITORIO.md) · [Funcionalidades](docs/funcionalidades/STATUS.md) · [Design](design/README.md) · [Documentação](docs/INDEX.md)

</div>

O Átrio reúne a liturgia do dia e as publicações da comunidade. Quem abre o aplicativo pode consultar as leituras, acompanhar conversas e reagir às publicações. O calendário brasileiro é calculado no próprio aparelho, permitindo que a identidade visual acompanhe o ano litúrgico mesmo sem conexão.

<p align="center">
  <img width="21%" src="app/src/main/assets/login-vitrais/login_vitral_advento.webp" alt="Vitral de Advento">
  <img width="21%" src="app/src/main/assets/login-vitrais/login_vitral_natal.webp" alt="Vitral de Natal">
  <img width="21%" src="app/src/main/assets/login-vitrais/login_vitral_quaresma.webp" alt="Vitral de Quaresma">
  <img width="21%" src="app/src/main/assets/login-vitrais/login_vitral_pascoa.webp" alt="Vitral de Páscoa">
</p>
<p align="center"><em>Advento · Natal · Quaresma · Páscoa</em><br>
Estudos de fundo para o login na variante de homologação <code>qaGeral</code>.</p>

## Como a data chega à interface

Em 1º de janeiro de 2028, o ano civil muda e o tempo do Natal continua. Esse caso mostra por que a interface precisa de uma regra de calendário própria.

1. **Calcular o período.** [LiturgicalCalendarBR](app/src/main/java/br/com/atriocatolico/LiturgicalCalendarBR.java) recebe uma data local e determina o tempo litúrgico. Os [testes de calendário](app/src/test/java/br/com/atriocatolico/LiturgicalCalendarBRTest.java) cobrem a virada do ano e as transições entre períodos.
2. **Selecionar a arte.** [LoginLiturgicalBackdrop](app/src/main/java/br/com/atriocatolico/LoginLiturgicalBackdrop.kt) associa seis períodos a arquivos WebP. A opção de aparência padrão usa o vitral do Tempo Comum.
3. **Carregar sem bloquear a tela.** O componente Compose usa `Dispatchers.IO` para carregar a imagem. A [suíte do login](app/src/test/java/br/com/atriocatolico/LoginLiturgicalBackdropTest.kt) verifica a correspondência entre datas, temas e arquivos.

## Outros caminhos pelo código

| Pergunta | Onde investigar |
| --- | --- |
| Como as leituras aparecem na tela? | [Conteúdo anual](app/src/main/java/br/com/atriocatolico/AnnualLiturgyReadings.kt) e [feed de liturgia](app/src/main/java/br/com/atriocatolico/DailyLiturgyFeed.kt) |
| Como o usuário escolhe uma reação? | [Seletor de emojis](app/src/main/java/br/com/atriocatolico/ReactionEmojiPicker.kt) e [reações na comunidade](app/src/main/java/br/com/atriocatolico/EngagementReactions.kt) |
| O que impede que um índice desatualizado exponha conversas após um bloqueio? | [Índice de conversas](firebase/qa-general/chat-inbox-peer-index.mjs) e [testes de autorização no emulador](tests/security/atrio-inbox-peer-authorization.test.mjs) |
| Como separar simulação e execução do Guardião? | [Validações antes da execução](tests/guardian-v2-executor-preflight.test.mjs) e [testes de simulação](tests/guardian-v2-shadow-cycle.test.mjs) |

## Verificação local

Na raiz do repositório, com Node.js 24, execute estas suítes sem credenciais ou acesso ao Firebase de produção.

```sh
node --test tests/guardian-v2-*.test.mjs firebase/qa-general/compose-parity-rules.test.mjs
```

Elas verificam restrições de execução do Guardião e a composição das regras para QA. Para testar permissões com contas fictícias, consulte a [configuração dos emuladores](.github/workflows/android-bots-ui.yml). O [catálogo de módulos](docs/funcionalidades/STATUS.md) distingue o que está no código do que ainda exige homologação ou implantação.

## Manutenção e distribuição

[Guia de manutenção](docs/manutencao.md) · [Fluxo de trabalho](docs/organizacao/FLUXO-DE-TRABALHO.md) · [Segurança](SECURITY.md) · [Histórico](CHANGELOG.md)

<details>
<summary><strong>Versão, compilação, instalação e limites das notificações</strong></summary>

### Qual é a última versão? (fonte única, sem número congelado)

**Não use um número copiado deste README, de um chat, da última PR ou do nome de
um arquivo para declarar a versão atual.**

- **Versão integrada no código principal:** os valores `versionName` e
  `versionCode` em
  [app/build.gradle.kts da main](app/build.gradle.kts). Essa é a única fonte
  de versão do código oficialmente integrado.
- **Compilação disponível:** conferir a execução correspondente ao mesmo commit
  em [GitHub Actions](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/workflows/build-apk.yml) e o artefato
  `atrio-catolico-release-assinado`. Código integrado não comprova que a
  compilação terminou ou que a instalação ocorreu.
- **Versão em desenvolvimento:** PRs e branches, como os projetos 0.19.x, são
  propostas e **não** versões já integradas.
- **Versão instalada:** conferir dentro do próprio Android em
  **Perfil > Minha conta > Átrio Católico · versão**. GitHub não consegue
  confirmar sozinho qual APK está no aparelho do proprietário.

### Consultar sempre a versão do GitHub, inclusive no Termux

Se o repositório já estiver disponível no Termux e o GitHub CLI autenticado:

```sh
python3 scripts/status_versao.py
```

A consulta padrão acessa **o GitHub remoto** e informa versão, commit e
compilação e disponibilidade do artefato release do mesmo commit, além das PRs abertas.
A consulta fixa o commit antes de ler a versão, evitando misturar resultados
quando outra atualização chega durante a consulta. O modo remoto não depende
de existir um Gradle válido na cópia local. Se não conseguir consultar
a API do repositório, apresenta **erro em vez de presumir uma versão antiga**.

Para conferir somente uma cópia local (que pode estar desatualizada):

```sh
python3 scripts/status_versao.py --local
```

Toda PR e atualização de `main` passa por
[`conferir-versao.yml`](.github/workflows/conferir-versao.yml), que confere
a sintaxe do Gradle e detecta regressões de `versionCode` e `versionName`: nas
PRs compara com `origin/main`. No push compara com o commit anterior ao envio.
O resultado do CI é uma verificação, não um bloqueio automático de pushes:
impedir a integração de um resultado reprovado depende das proteções da branch.

### Estado das notificações — confira a versão antes de responder

- Desde a **0.16.0**, existe uma central de notificações dentro do app.
- A **0.17.0** adicionou o recebimento opcional de FCM e registro protegido
  de tokens. Isso **não** ativa um emissor automático por si só.
- A **0.18.0** adicionou verificação voluntária em segundo plano com
  WorkManager, aproximadamente a cada 30 minutos quando o Android permitir.
  Pode avisar com o aplicativo fora da tela, sem ser push instantâneo.
  Consulte [documentação do funcionamento e limites](docs/avisos-background-v0180.md).
- Recursos propostos em **0.19.0** precisam ser examinados quanto a PR,
  integração, compilação, infraestrutura e custos antes de se dizer que estão ativos.

Nenhum backend pago é ativado por este README ou pela consulta de versão.

### Compilar e instalar

1. Consulte o commit principal e a versão pelo script.
2. Entre no [workflow de APK](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/workflows/build-apk.yml) e
   confira **conclusão success para o commit correspondente**.
3. Baixe o artefato **atrio-catolico-release-assinado** do workflow validado.
4. Instale o APK com o mesmo identificador `br.com.atriocatolico`, assinado
   com a mesma chave JKS permanente e com `versionCode` maior. Assim a
   atualização pode ocorrer sobre o aplicativo anterior sem desinstalação.
5. Confirme a versão efetivamente instalada em **Perfil > Minha conta**.
6. Teste as funções novas no aparelho. Sucesso de compilação não substitui
   essa validação.

**Segurança:** não publicar keystore, senhas, chaves privadas nem
credenciais administrativas no GitHub, no APK ou nas conversas. Alterações
de regras e infraestrutura Firebase em produção exigem autorização separada.
O branch de backup protegido deve permanecer intocado.

</details>

<details>
<summary><strong>Política de integração contínua e registro histórico</strong></summary>

### GitHub Actions — política de minutos do repositório público

Enquanto este repositório permanecer **público** e seus jobs usarem **runners
padrão hospedados pelo GitHub** (como `ubuntu-latest`), a execução é
**gratuita, sem franquia mensal de minutos**. Essa condição não elimina limites
de concorrência, filas, duração de jobs, caches e armazenamento. Runners
maiores/avançados ou a mudança do repositório para privado podem alterar custos.

Por isso, as otimizações de CI devem priorizar **segurança, estabilidade,
paralelismo e tempo de entrega**, sem remover checks para poupar minutos
que não são cobrados nessa modalidade. Consulte a
[política e fontes oficiais](docs/ci/politica-minutos-actions-repositorio-publico.md).

### Histórico

O [tutorial da fase inicial (0.4)](docs/tutorial-inicial-v04.md) foi preservado
como registro histórico. Ele não descreve o estado atual do aplicativo.


</details>

## Licença e direitos autorais

**Átrio Católico — software proprietário, com todos os direitos reservados.**
A publicação do repositório para consulta não concede permissão geral para
copiar, modificar, redistribuir ou comercializar o código original.
Consulte o [aviso de licença proprietária](LICENSE) para os limites de uso,
os direitos de terceiros e a forma de solicitar autorização.
