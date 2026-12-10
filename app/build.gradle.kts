import java.net.URI
import java.nio.file.Files
import java.security.MessageDigest

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Prévia visual v2: somente demonstração local, sem Firebase ou push oficiais.
val atrioDesignPreview = System.getenv("ATRIO_DESIGN_PREVIEW") == "1"
// A QA OTA usa um pacote isolado .otalab e não toca Firebase de produção.
// Por isso NÃO aplica Google Services nesse build exclusivamente Debug.
val atrioOtaQaLoopback = System.getenv("ATRIO_OTA_QA_LOOPBACK") == "1"
// O piloto NÃO é uma publicacao: somente um buildType distinto, nao depuravel,
// com pacote e certificado oficiais. O modo normal fica completamente intocado.
val atrioOtaReleasePilot = System.getenv("ATRIO_OTA_RELEASE_PILOT") == "1"
val atrioOtaPilotCompileOnly = System.getenv("ATRIO_OTA_PILOT_COMPILE_ONLY") == "1"
val atrioOtaPilotEnabled = atrioOtaReleasePilot || atrioOtaPilotCompileOnly
// QA Geral usa emuladores por padrão. A homologação física é um build opt-in.
val atrioQaGeralBuild = System.getenv("ATRIO_QA_GERAL_BUILD") == "1"
val atrioQaGeralCelularPilot = System.getenv("ATRIO_QA_GERAL_CELULAR_PILOT") == "1"
val atrioQaGeralRemote = System.getenv("ATRIO_QA_GERAL_REMOTE_BUILD") == "1"
val atrioQaNavigationPreview = System.getenv("ATRIO_QA_NAVIGATION_PREVIEW") == "1"
require(!atrioQaNavigationPreview || (atrioQaGeralBuild && !atrioQaGeralRemote)) {
    "Navegação nova: somente QA Geral com emulador local."
}
val atrioQaScopedCaseLab = System.getenv("ATRIO_QA_MODERATION_CASE_LAB") == "1"
val atrioQaScopedCaseOrigin = System.getenv("ATRIO_QA_MODERATION_CASE_ORIGIN").orEmpty()
require((!atrioQaScopedCaseLab && atrioQaScopedCaseOrigin.isBlank()) ||
    (atrioQaScopedCaseLab && atrioQaGeralBuild && atrioQaGeralCelularPilot &&
        !atrioQaGeralRemote && atrioQaScopedCaseOrigin == "https://127.0.0.1:8095")) {
    "Atendimento de caso exige QA Geral local e HTTPS no loopback; integração remota fechada."
}

val atrioQaInboxDiscovery = System.getenv("ATRIO_QA_INBOX_DISCOVERY") == "1"
require(!atrioQaInboxDiscovery || (atrioQaGeralBuild && !atrioQaGeralRemote)) {
    "A descoberta de Conversas exige o QA Geral local."
}
val atrioQaGeralPush = System.getenv("ATRIO_QA_GERAL_PUSH_BUILD") == "1"
val atrioQaProfileV5 = System.getenv("ATRIO_QA_PROFILE_V5") == "1"
val atrioQaProfileV6 = System.getenv("ATRIO_QA_PROFILE_V6") == "1"
val atrioQaConversationNoticeLab = System.getenv("ATRIO_QA_CONVERSATION_NOTICE_LAB") == "1"
require(!atrioQaConversationNoticeLab ||
    (atrioQaGeralBuild && atrioQaGeralCelularPilot && !atrioQaGeralRemote && !atrioQaGeralPush)) {
    "Avisos de Conversas exigem o APK QA Geral Celular local com rede emulada."
}
val atrioQaGeralCelularFicticio = System.getenv("ATRIO_QA_GERAL_CELULAR_FICTICIO") == "1"
val atrioQaGeralCelularFunctional = System.getenv("ATRIO_QA_GERAL_CELULAR_FUNCIONAL") == "1"
val atrioQaTimelineOrigin = System.getenv("ATRIO_QA_TIMELINE_ORIGIN").orEmpty()
require(atrioQaTimelineOrigin.isEmpty() ||
    (atrioQaTimelineOrigin == "https://atrio-timeline-qa.atrio-catolico.workers.dev" &&
        atrioQaGeralBuild && atrioQaGeralRemote && atrioQaGeralCelularFunctional &&
        !atrioQaGeralCelularFicticio && !atrioQaGeralPush && !atrioQaNavigationPreview)) {
    "Linha do tempo remota: somente APK QA Geral funcional e origem exclusiva aprovada."
}
// O CI confere a identidade da rodada sem usar a configuração do celular nem o fluxo protegido.
val atrioQaGeralCelularRoundFixture = System.getenv("ATRIO_QA_GERAL_CELULAR_RODADA_FIXTURE") == "1"
val atrioQaGeralCelularRound41 = System.getenv("ATRIO_QA_GERAL_CELULAR_RODADA") == "1"
val atrioQaGeralCelularRound42 = System.getenv("ATRIO_QA_GERAL_CELULAR_RODADA42") == "1"
val atrioQaGeralCelularRound43 = System.getenv("ATRIO_QA_GERAL_CELULAR_RODADA43") == "1"
val atrioQaGeralCelularRound43Fixture = System.getenv("ATRIO_QA_GERAL_CELULAR_RODADA43_FIXTURE") == "1"
val atrioQaGeralCelularRound43NoticeLab = System.getenv("ATRIO_QA_GERAL_CELULAR_RODADA43_NOTICE_LAB") == "1"
val atrioQaGeralCelularRound62 = System.getenv("ATRIO_QA_GERAL_CELULAR_RODADA62") == "1"
val atrioQaGeralCelularRound63 = System.getenv("ATRIO_QA_GERAL_CELULAR_RODADA63") == "1"
val atrioQaGeralCelularRound64 = System.getenv("ATRIO_QA_GERAL_CELULAR_RODADA64") == "1"
val atrioQaGeralCelularRound65 = System.getenv("ATRIO_QA_GERAL_CELULAR_RODADA65") == "1"
val atrioQaGeralCelularRound66 = System.getenv("ATRIO_QA_GERAL_CELULAR_RODADA66") == "1"
val atrioQaGeralCelularRound67 = System.getenv("ATRIO_QA_GERAL_CELULAR_RODADA67") == "1"
val atrioQaGeralCelularRound68 = System.getenv("ATRIO_QA_GERAL_CELULAR_RODADA68") == "1"
val atrioQaGeralCelularRound69 = System.getenv("ATRIO_QA_GERAL_CELULAR_RODADA69") == "1"
val atrioQaGeralCelularRound70 = System.getenv("ATRIO_QA_GERAL_CELULAR_RODADA70") == "1"
val atrioQaGeralCelularRound71 = System.getenv("ATRIO_QA_GERAL_CELULAR_RODADA71") == "1"
val atrioQaGeralCelularRound72 = System.getenv("ATRIO_QA_GERAL_CELULAR_RODADA72") == "1"
val atrioQaGeralCelularRound73 = System.getenv("ATRIO_QA_GERAL_CELULAR_RODADA73") == "1"
val atrioQaGeralCelularRound74 = System.getenv("ATRIO_QA_GERAL_CELULAR_RODADA74") == "1"
val atrioQaGeralCelularRound75 = System.getenv("ATRIO_QA_GERAL_CELULAR_RODADA75") == "1"
val atrioQaGeralCelularRound76 = System.getenv("ATRIO_QA_GERAL_CELULAR_RODADA76") == "1"
val atrioQaGeralCelularRound77 = System.getenv("ATRIO_QA_GERAL_CELULAR_RODADA77") == "1"
val atrioQaProfileV5Round =
    atrioQaGeralCelularRound64 || atrioQaGeralCelularRound65 ||
        atrioQaGeralCelularRound66 || atrioQaGeralCelularRound67 || atrioQaGeralCelularRound68 || atrioQaGeralCelularRound69 || atrioQaGeralCelularRound70 || atrioQaGeralCelularRound71 || atrioQaGeralCelularRound72 || atrioQaGeralCelularRound73 || atrioQaGeralCelularRound74 || atrioQaGeralCelularRound75 || atrioQaGeralCelularRound76 || atrioQaGeralCelularRound77
val atrioQaProfileV6Round = atrioQaGeralCelularRound66 || atrioQaGeralCelularRound67 || atrioQaGeralCelularRound68 || atrioQaGeralCelularRound69 || atrioQaGeralCelularRound70 || atrioQaGeralCelularRound71 || atrioQaGeralCelularRound72 || atrioQaGeralCelularRound73 || atrioQaGeralCelularRound74 || atrioQaGeralCelularRound75 || atrioQaGeralCelularRound76 || atrioQaGeralCelularRound77
require(!atrioQaProfileV6Round || atrioQaProfileV6) { "QA66/67/68/69/70/71/72/73/74/75/76/77 exigem o Perfil V6." }
require(!atrioQaProfileV6 || (atrioQaProfileV5 && atrioQaGeralBuild && !atrioQaGeralPush &&
    ((atrioQaGeralCelularPilot && !atrioQaGeralRemote && !atrioQaProfileV5Round) ||
     (atrioQaProfileV6Round && atrioQaGeralRemote && !atrioQaGeralCelularPilot)))) {
    "Perfil V6: somente laboratório QA Geral local ou QA66/67/68/69/70/71/72/73/74/75/76/77 funcional, com V5 e sem push."
}
// O Perfil V5 funcional usa somente rodadas explicitamente admitidas e a identidade de QA.
val atrioQaProfileV5Functional = atrioQaProfileV5Round && atrioQaProfileV5
require(!atrioQaProfileV5 || (atrioQaGeralBuild && !atrioQaGeralPush &&
    ((atrioQaGeralCelularPilot && !atrioQaGeralRemote && !atrioQaProfileV5Round) ||
     (atrioQaProfileV5Functional && atrioQaGeralRemote && !atrioQaGeralCelularPilot)))) {
    "Perfil V5: somente laboratório local ou rodada funcional V5 do QA Geral, sem push."
}
require(!(atrioQaGeralCelularRound62 || atrioQaGeralCelularRound63 || atrioQaProfileV5Round) ||
    (atrioQaGeralBuild && atrioQaGeralRemote && atrioQaGeralCelularFunctional &&
        !atrioQaGeralCelularFicticio && !atrioQaGeralPush && !atrioQaGeralCelularPilot &&
        !atrioQaGeralCelularRound41 && !atrioQaGeralCelularRound42 && !atrioQaGeralCelularRound43 &&
        !atrioQaGeralCelularRoundFixture && !atrioQaGeralCelularRound43Fixture &&
        !atrioQaGeralCelularRound43NoticeLab &&
        System.getenv("ATRIO_QA_GERAL_CELULAR_APP_ID") == "1:835727158563:android:4258e81cc0ccc4df5cb096")) {
    "QA62/63/64/65/66/67/68/69/70/71/72/73/74/75/76/77 só aceitam o aplicativo Firebase de QA registrado e a variante funcional sem push."
}
require(listOf(atrioQaGeralCelularRound41, atrioQaGeralCelularRound42,
    atrioQaGeralCelularRound43, atrioQaGeralCelularRound62, atrioQaGeralCelularRound63,
    atrioQaGeralCelularRound64, atrioQaGeralCelularRound65, atrioQaGeralCelularRound66,
    atrioQaGeralCelularRound67, atrioQaGeralCelularRound68, atrioQaGeralCelularRound69,
    atrioQaGeralCelularRound70, atrioQaGeralCelularRound71, atrioQaGeralCelularRound72, atrioQaGeralCelularRound73, atrioQaGeralCelularRound74, atrioQaGeralCelularRound75, atrioQaGeralCelularRound76, atrioQaGeralCelularRound77).count { it } <= 1) {
    "Escolha somente uma rodada de QA Geral Celular."
}
val atrioQaGeralCelularRound =
    atrioQaGeralCelularRound41 || atrioQaGeralCelularRound42 || atrioQaGeralCelularRound43
val atrioQaCelularNavigation = System.getenv("ATRIO_QA_CELULAR_NAVIGATION") == "1"
require(!(atrioQaGeralCelularRound63 || atrioQaProfileV5Round) || atrioQaCelularNavigation) {
    "QA63/64/65/66/67/68/69/70/71/72/73/74/75/76/77 exigem a navegação de cinco abas e o Feed 2.0."
}
require(!atrioQaProfileV5Round || atrioQaProfileV5Functional) {
    "QA64/65/66/67/68/69/70/71/72/73/74/75/76/77 exigem o Perfil V5."
}
require(!atrioQaCelularNavigation || (atrioQaGeralBuild && atrioQaGeralRemote &&
    atrioQaGeralCelularFunctional && (atrioQaGeralCelularRound || atrioQaGeralCelularRound62 ||
        atrioQaGeralCelularRound63 || atrioQaProfileV5Round) &&
    !atrioQaGeralCelularFicticio && !atrioQaGeralCelularRoundFixture &&
    !atrioQaGeralCelularRound43Fixture && !atrioQaGeralCelularRound43NoticeLab &&
    !atrioQaGeralCelularPilot && !atrioQaGeralPush)) {
    "Navegação Celular: somente rodada funcional remota do QA Geral."
}
val atrioQaNoticeOrigin = System.getenv("ATRIO_QA_CONVERSATION_NOTICE_ORIGIN").orEmpty()
if (atrioQaNoticeOrigin.isNotEmpty()) {
    require(atrioQaGeralBuild && atrioQaGeralCelularFunctional &&
        (atrioQaGeralCelularRound43 || atrioQaGeralCelularRound43Fixture) && !atrioQaConversationNoticeLab) {
        "A origem do Worker de avisos exige a rodada funcional do QA Geral Celular."
    }
    val host = runCatching { URI(atrioQaNoticeOrigin).host }.getOrNull().orEmpty()
    require(atrioQaNoticeOrigin == "https://$host" &&
        host.substringAfterLast('.', "").matches(Regex("[a-z]{2,63}")) &&
        host != "atrio-push.atrio-catolico.workers.dev" &&
        !host.endsWith(".local") && !host.endsWith(".localhost") && host == host.lowercase()) {
        "Informe a origem HTTPS exclusiva da rodada, sem porta, caminho ou parâmetros."
    }
}
require(!atrioQaGeralCelularRound43 || (atrioQaNoticeOrigin.isNotEmpty() &&
    !atrioQaNoticeOrigin.endsWith(".invalid"))) {
    "A rodada física 43 exige a origem HTTPS real e exclusiva do QA."
}
require(!atrioQaGeralCelularRound43Fixture ||
    (atrioQaGeralCelularRoundFixture && !atrioQaGeralCelularRound)) {
    "A rodada 43 deste ensaio exige a configuração fictícia exclusiva."
}
require(!atrioQaGeralCelularRound43NoticeLab ||
    (atrioQaGeralBuild && atrioQaGeralCelularPilot && !atrioQaGeralRemote && !atrioQaGeralPush &&
        !atrioQaGeralCelularRound43Fixture && !atrioQaGeralCelularRound &&
        atrioQaConversationNoticeLab)) {
    "O ensaio 43 de avisos só aceita o laboratório Celular local, sem Firebase remoto ou push."
}
val atrioQaGeralCelularUnsigned = System.getenv("ATRIO_QA_GERAL_CELULAR_UNSIGNED_BUILD") == "1"
val atrioQaGeralCelularPairCode = System.getenv("ATRIO_QA_GERAL_CELULAR_PAIR_CODE").orEmpty()
require(atrioQaGeralCelularPairCode.isEmpty() ||
    (atrioQaGeralCelularUnsigned && atrioQaGeralCelularPairCode in setOf("38", "39"))) {
    "O par de atualização QA Celular exige o build fictício sem assinatura e versionCode 38 ou 39."
}
require(!atrioQaGeralCelularUnsigned || atrioQaGeralCelularFicticio) {
    "O build sem assinatura é exclusivo do QA Geral Celular fictício."
}
require(!atrioQaGeralCelularFicticio || (atrioQaGeralRemote && !atrioQaGeralPush)) {
    "O pacote QA Geral Celular fictício requer o build dedicado e mantém o push desabilitado."
}
require(!atrioQaGeralPush || atrioQaGeralRemote) {
    "O Push do QA Geral requer o build dedicado para celular."
}
require(!atrioQaGeralCelularFunctional ||
    (atrioQaGeralRemote && !atrioQaGeralCelularFicticio && !atrioQaGeralPush)) {
    "QA Geral Celular funcional exige o build remoto dedicado, sem modo fictício nem push."
}
val atrioQaGeralRemoteProject = if (atrioQaGeralCelularFicticio)
    "atrio-catolico-qa-geral-ficticio" else "atrio-catolico-qa-general"
val atrioQaGeralLegacyAppId = "1:835727158563:android:618218ab4be326d75cb096"
val atrioQaGeralRegisteredAppId = "1:835727158563:android:4258e81cc0ccc4df5cb096"
val atrioQaGeralFunctionalFixtureAppId = "1:835727158563:android:0000000000000000000000"
val atrioQaGeralRemoteAppId = when {
    atrioQaGeralCelularFicticio -> "1:000000000000:android:0000000000000000000000"
    atrioQaGeralCelularFunctional -> System.getenv("ATRIO_QA_GERAL_CELULAR_APP_ID").orEmpty().also {
        require(it in setOf(
            atrioQaGeralRegisteredAppId,
            atrioQaGeralFunctionalFixtureAppId
        )) {
            "Informe o App ID independente do pacote novo no Firebase de QA Geral."
        }
    }
    else -> atrioQaGeralLegacyAppId
}
require(!atrioQaGeralCelularRoundFixture ||
    (atrioQaGeralCelularFunctional && atrioQaGeralRemoteAppId == atrioQaGeralFunctionalFixtureAppId)) {
    "O ensaio da rodada em dois celulares exige a configuração fictícia do build funcional."
}
require(!atrioQaGeralCelularRound ||
    (atrioQaGeralCelularFunctional && !atrioQaGeralCelularRoundFixture &&
        atrioQaGeralRemoteAppId == atrioQaGeralRegisteredAppId)) {
    "A rodada física exige o App ID registrado do QA Geral Celular."
}
require(!atrioQaGeralCelularPilot ||
    (atrioQaGeralBuild && !atrioQaGeralRemote && !atrioQaGeralPush)) {
    "O piloto QA Celular exige a variante QA Geral exclusiva do Emulator."
}
val atrioQaGeralPackageSuffix = if (atrioQaGeralCelularFicticio ||
    atrioQaGeralCelularFunctional || atrioQaGeralCelularPilot) ".qageral.celular" else ".qageral"
require(!atrioQaGeralRemote || atrioQaGeralBuild) {
    "A homologação física requer o build QA Geral."
}
if (atrioQaGeralBuild) {
    require(!atrioDesignPreview && !atrioOtaQaLoopback && !atrioOtaPilotEnabled &&
        System.getenv("ATRIO_CHAT_QA_BUILD") != "1" &&
        System.getenv("ATRIO_PERFIL_QA_BUILD") != "1") {
        "QA Geral nao combina variantes restritas, preview ou OTA."
    }
    require(gradle.startParameter.taskNames.isNotEmpty() &&
        gradle.startParameter.taskNames.all {
            it.substringAfterLast(':') in setOf(
                "assembleQaGeral", "assembleQaGeralAndroidTest",
                "connectedQaGeralAndroidTest", "testQaGeralUnitTest"
            )
        }) { "QA Geral: somente tarefas explicitas da variante local." }
    require(listOf(
        "ATRIO_PUSH_WORKER_URL", "ATRIO_AVATAR_WORKER_URL",
        "ATRIO_GUARDIAN_V2_WORKER_URL", "ATRIO_CHAT_QA_WORKER_URL",
        "ATRIO_SIGNING_STORE_FILE", "ATRIO_SIGNING_STORE_PASSWORD",
        "ATRIO_SIGNING_KEY_ALIAS", "ATRIO_SIGNING_KEY_PASSWORD",
        "GOOGLE_APPLICATION_CREDENTIALS", "FIREBASE_SERVICE_ACCOUNT_JSON"
    ).all { System.getenv(it).isNullOrBlank() }) {
        "QA Geral nao aceita endpoints, credenciais Admin ou assinatura real."
    }
    val qaConfig = file("src/qaGeral/google-services.json")
    require(listOf(
        "google-services.json", "src/chatQa/google-services.json", "src/perfilQa/google-services.json"
    ).none { file(it).exists() }) {
        "QA Geral exige checkout sem configuração Firebase oficial ou de outras variantes."
    }
    if (atrioQaGeralRemote) {
        val allowedTasks = if (atrioQaGeralCelularFicticio || atrioQaGeralCelularFunctional) {
            setOf("assembleQaGeral", "testQaGeralUnitTest")
        } else {
            setOf("assembleQaGeral")
        }
        require(gradle.startParameter.taskNames.all { it.substringAfterLast(':') in allowedTasks }) {
            "QA Geral para celular: somente compilação e testes unitários nos modos do pacote novo."
        }
        val gate = mutableListOf(
            "python3", rootProject.file("scripts/qa_geral_remote_build_gate.py").absolutePath,
            qaConfig.absolutePath, atrioQaGeralRemoteProject, atrioQaGeralRemoteAppId,
            "br.com.atriocatolico$atrioQaGeralPackageSuffix"
        )
        if (atrioQaGeralCelularFunctional) gate.add("--functional")
        val preflight = ProcessBuilder(gate).inheritIO().start()
        require(preflight.waitFor() == 0) { "Configuração Firebase do QA Geral para celular recusada." }
        if (atrioQaProfileV5Functional) {
            // O fluxo protegido fornece o overlay privado antes da compilação.
            // A ausência de arte não pode virar um APK QA64/65/66/67/68/69/70 com fallback sem aviso.
            val expectedStainedGlass = mapOf(
                "advento" to "8bc914568a7553cd7dc40b4b7df0a1c0cea0fa3250142fadd773ce16760b8c39",
                "comum" to "142f3ac2b08339f81ed038653c3c5c51cffdfde29f2ed19453fede76fb395bd2",
                "institucional" to "1d146b4a480d79ae08aa80b28715e38ee74d3f56cf442e65079b385b45926dc4",
                "natal" to "bde2d499948c30796461882d3c69055a750dee853d1bed5fbdacf5b44aa790f9",
                "pascal" to "5ca8c4c4e4eb7b8f017aba74a794eabd99801e170fa076d4b4925d14d6e8a149",
                "quaresma" to "78e836cc5acb0f510a531ea619ec94ce4aa55ca56e3077465b48c8e7b1c31be8",
                "triduo" to "50e7cf0925e7d6e88f223c4ad99787266ce5f1710aea2adb6d3b0d9d6b92cabf"
            )
            for ((name, expectedSha) in expectedStainedGlass) {
                val asset = file("src/qaGeral/res/drawable-nodpi/perfil_v5_vitral_$name.webp")
                require(asset.isFile && asset.length() in 1L..120_000L &&
                    !Files.isSymbolicLink(asset.toPath())) {
                    "QA64/65/66/67/68/69/70: arquivo privado ausente ou inválido ($name)."
                }
                val actualSha = MessageDigest.getInstance("SHA-256").digest(asset.readBytes())
                    .joinToString("") { "%02x".format(it) }
                require(actualSha == expectedSha) { "QA64/65/66/67/68/69/70: vitral diferente do aprovado ($name)." }
            }
        }
    } else {
        require(!qaConfig.exists()) { "QA Geral local não usa google-services.json." }
    }
}
// O chat QA possui pacote e Firebase próprios; nunca habilitar por padrão.
val atrioChatQaBuild = System.getenv("ATRIO_CHAT_QA_BUILD") == "1"
// O Worker QA nao oferece acesso publico. Sem relay, apenas build isolado.
val atrioChatQaOffline = System.getenv("ATRIO_CHAT_QA_OFFLINE_ONLY") == "1"
if (atrioChatQaBuild) {
    require(System.getenv("ATRIO_CHAT_QA_OFFLINE_ONLY").orEmpty() in setOf("", "1")) {
        "Chat QA: modo offline invalido."
    }
    if (atrioChatQaOffline) {
        require(System.getenv("ATRIO_CHAT_QA_WORKER_URL").isNullOrBlank()) {
            "Chat QA offline nunca incorpora URL de Worker."
        }
    }
    require(!atrioDesignPreview && !atrioOtaQaLoopback && !atrioOtaPilotEnabled &&
        System.getenv("ATRIO_PERFIL_QA_BUILD") != "1") {
        "Chat QA nao pode coexistir com Perfil QA, preview, OTA ou piloto."
    }
    require(gradle.startParameter.taskNames.isNotEmpty() &&
        gradle.startParameter.taskNames.all {
            it.substringAfterLast(':') == "assembleChatQa"
        }) { "Chat QA: exclusivamente assembleChatQa." }
    require(listOf(
        "ATRIO_PUSH_WORKER_URL", "ATRIO_AVATAR_WORKER_URL",
        "ATRIO_GUARDIAN_V2_WORKER_URL", "ATRIO_SIGNING_STORE_FILE",
        "ATRIO_SIGNING_STORE_PASSWORD", "ATRIO_SIGNING_KEY_ALIAS",
        "ATRIO_SIGNING_KEY_PASSWORD",
        "GOOGLE_APPLICATION_CREDENTIALS", "FIREBASE_SERVICE_ACCOUNT_JSON"
    ).all { System.getenv(it).isNullOrBlank() }) {
        "Chat QA exige ambiente sem URLs gerais, credenciais de Admin ou assinatura."
    }
    require(file("src/chatQa/google-services.json").isFile) {
        "Chat QA exige um google-services.json de QA separado."
    }
    val preflight = ProcessBuilder(
        "python3", rootProject.file("scripts/chat_qa_build_gate.py").absolutePath
    ).directory(rootProject.projectDir).inheritIO().start()
    require(preflight.waitFor() == 0) {
        "Chat QA bloqueado pelo preflight offline."
    }
}
// O build Perfil QA e opt-in; nunca participa do APK oficial.
val atrioPerfilQaBuild = System.getenv("ATRIO_PERFIL_QA_BUILD") == "1"
if (atrioPerfilQaBuild) {
    require(!atrioDesignPreview && !atrioOtaQaLoopback && !atrioOtaPilotEnabled &&
        System.getenv("ATRIO_CHAT_QA_BUILD") != "1") {
        "Perfil QA nao pode coexistir com Chat QA, preview, OTA ou piloto."
    }
    require(gradle.startParameter.taskNames.isNotEmpty() &&
        gradle.startParameter.taskNames.all { it.substringAfterLast(':') == "assemblePerfilQa" }) {
        "Perfil QA: executar somente :app:assemblePerfilQa."
    }
    require(listOf(
        "ATRIO_PUSH_WORKER_URL", "ATRIO_AVATAR_WORKER_URL",
        "ATRIO_GUARDIAN_V2_WORKER_URL", "ATRIO_CHAT_QA_WORKER_URL",
        "ATRIO_SIGNING_STORE_FILE", "ATRIO_SIGNING_STORE_PASSWORD",
        "ATRIO_SIGNING_KEY_ALIAS", "ATRIO_SIGNING_KEY_PASSWORD",
        "GOOGLE_APPLICATION_CREDENTIALS", "FIREBASE_SERVICE_ACCOUNT_JSON"
    ).all { System.getenv(it).isNullOrBlank() }) {
        "Perfil QA exige ambiente sem endpoints, credenciais de Admin ou assinatura oficial."
    }
    require(file("src/perfilQa/google-services.json").isFile) {
        "Perfil QA exige sua configuracao exclusiva; nao usar google-services.json oficial."
    }
    val qaPreflight = ProcessBuilder(
        "python3", rootProject.file("scripts/perfil_qa_build_gate.py").absolutePath
    ).directory(rootProject.projectDir).inheritIO().start()
    require(qaPreflight.waitFor() == 0) {
        "Perfil QA bloqueado pelo verificador local de identidade Firebase."
    }
}
require(!(atrioOtaQaLoopback && atrioOtaPilotEnabled)) {
    "Laboratorio Debug e piloto Release nao podem ser ativos juntos."
}
require(!(atrioOtaReleasePilot && atrioOtaPilotCompileOnly)) {
    "Use somente um modo de piloto por vez."
}
if (atrioDesignPreview) {
    require(!atrioOtaQaLoopback && !atrioOtaPilotEnabled) {
        "Previa de design nao pode coexistir com laboratorio OTA ou piloto Release."
    }
    require(gradle.startParameter.taskNames.all { task ->
        task.substringAfterLast(':').lowercase() in setOf("assembledebug", "clean")
    }) {
        "Previa de design: somente assembleDebug e clean sao permitidos."
    }
    require(listOf(
        "ATRIO_PUSH_WORKER_URL", "ATRIO_GUARDIAN_V2_WORKER_URL",
        "ATRIO_AVATAR_WORKER_URL", "ATRIO_SIGNING_STORE_FILE",
        "ATRIO_SIGNING_STORE_PASSWORD", "ATRIO_SIGNING_KEY_ALIAS",
        "ATRIO_SIGNING_KEY_PASSWORD"
    ).all { System.getenv(it).isNullOrBlank() }) {
        "A previa de design nao aceita endpoints, credenciais nem assinatura de producao."
    }
}
if (atrioOtaReleasePilot) {
    require(System.getenv("ATRIO_OTA_PILOT_CONFIRM") == "HOMOLOGAR ATRIO SEM PUBLICAR") {
        "Confirmacao explicita para gerar candidato de homologacao ausente."
    }
    require(gradle.startParameter.taskNames.isNotEmpty() &&
        gradle.startParameter.taskNames.all { task ->
            task.substringAfterLast(':') == "assembleOtaPilot"
        }) { "Candidato piloto so pode ser gerado exclusivamente por :app:assembleOtaPilot." }
}
val atrioPilotCode = (System.getenv("ATRIO_OTA_PILOT_VERSION_CODE") ?: "36").toIntOrNull()
    ?: error("versionCode do piloto invalido")
val atrioPilotName = System.getenv("ATRIO_OTA_PILOT_VERSION_NAME") ?: "0.20.1"
require(atrioPilotCode >= 36 && Regex("[0-9]+\\.[0-9]+\\.[0-9]+").matches(atrioPilotName)) {
    "Piloto exige versao posterior ao Release historico 0.20.0/code35."
}
if (atrioOtaQaLoopback && gradle.startParameter.taskNames.any { task ->
    val name = task.substringAfterLast(':').lowercase()
    name.contains("release") || name == "assemble" || name == "build" || name == "bundle"
}) {
    error("O laboratorio OTA isolado nunca pode compilar APK ou bundle Release.")
}
// Com app/google-services.json presente, o Google Services gera os recursos Firebase.
// Sem o arquivo, este projeto ainda pode ser compilado em modo demonstração.
if ((file("google-services.json").exists() || atrioPerfilQaBuild || atrioChatQaBuild ||
        atrioQaGeralRemote) && !atrioOtaQaLoopback && !atrioDesignPreview) {
    apply(plugin = "com.google.gms.google-services")
}

// Dados de assinatura chegam somente como variaveis de ambiente do CI.
// Sem eles, o build debug continua identico e o release nao e assinado.
val atrioStoreFile = System.getenv("ATRIO_SIGNING_STORE_FILE")
val atrioStorePassword = System.getenv("ATRIO_SIGNING_STORE_PASSWORD")
val atrioKeyAlias = System.getenv("ATRIO_SIGNING_KEY_ALIAS")
val atrioKeyPassword = System.getenv("ATRIO_SIGNING_KEY_PASSWORD")
if (atrioOtaReleasePilot) {
    require(listOf(atrioStoreFile, atrioStorePassword, atrioKeyAlias, atrioKeyPassword)
        .all { !it.isNullOrBlank() }) {
        "Piloto real exige certificado oficial e assinatura permanente; nao aceitar APK unsigned."
    }
}

// Versão do APK de testes: avançar para 2, 3, ... a cada NOVA atualização Debug.
// Candidato OTA publico 0.20.4 / versionCode 39; manter aprovacao manual, certificado permanente e mesmo applicationId.
// Laboratorio OTA: apenas Debug construido deliberadamente com esta variavel.
// O piloto Release é outro buildType, habilitado somente por confirmacao manual.
val atrioDebugPatch = 10
val atrioDebugVersionName = "0.19.$atrioDebugPatch"
val atrioDebugVersionCode = 27 + atrioDebugPatch

android {
    namespace = "br.com.atriocatolico"
    compileSdk = 36

    defaultConfig {
        applicationId = "br.com.atriocatolico"
        testInstrumentationRunner = "br.com.atriocatolico.QaAndroidTestRunner"
        minSdk = 26
        targetSdk = 35
        versionCode = 39
        versionName = "0.20.4"
        buildConfigField("String", "ATRIO_VISIBLE_VERSION", "\"0.20.4\"")
        buildConfigField("boolean", "ATRIO_QA_GERAL_REMOTE", "false")
        buildConfigField("String", "ATRIO_QA_TIMELINE_ORIGIN", "\"\"")
        buildConfigField("boolean", "ATRIO_QA_PROFILE_V5", "false")
        buildConfigField("boolean", "ATRIO_QA_PROFILE_V6", "false")
        buildConfigField("boolean", "ATRIO_QA_PROFILE_V5_FUNCTIONAL", "false")
        buildConfigField("boolean", "ATRIO_QA_NAVIGATION_PREVIEW", "false")
        buildConfigField("boolean", "ATRIO_QA_CELULAR_NAVIGATION", "false")
        buildConfigField("boolean", "ATRIO_QA_GERAL_CELULAR_PILOT", "false")
        buildConfigField("String", "ATRIO_QA_SCOPED_CASE_ORIGIN", "\"\"")
        buildConfigField("boolean", "ATRIO_QA_GERAL_CELULAR_RODADA", "false")
        buildConfigField("boolean", "ATRIO_QA_GERAL_CELULAR_FICTICIO", "false")
        buildConfigField("boolean", "ATRIO_QA_GERAL_CELULAR_FUNCIONAL", "false")
        buildConfigField("boolean", "ATRIO_QA_INBOX_DISCOVERY", "false")
        buildConfigField("boolean", "ATRIO_QA_GERAL_PUSH", "false")
        buildConfigField("boolean", "ATRIO_QA_CONVERSATION_NOTICE_LAB", "false")
        buildConfigField("String", "ATRIO_QA_CONVERSATION_NOTICE_ORIGIN", "\"\"")
        buildConfigField("String", "ATRIO_QA_CONVERSATION_NOTICE_LAB_URL", "\"\"")
        buildConfigField("String", "ATRIO_QA_GERAL_PROJECT_ID", "\"\"")
        buildConfigField("String", "ATRIO_QA_GERAL_APP_ID", "\"\"")
        val relayUrl = System.getenv("ATRIO_PUSH_WORKER_URL").orEmpty()
        val allowed = Regex("^https://[a-zA-Z0-9-]+\\.[a-zA-Z0-9-]+\\.workers\\.dev$")
        require(relayUrl.isBlank() || allowed.matches(relayUrl)) { "ATRIO_PUSH_WORKER_URL invalida" }
        buildConfigField("String", "PUSH_RELAY_URL", "\"$relayUrl\"")
        // O V2 nunca reutiliza o Worker de push V1; por padrão está desabilitado.
        val guardianV2Url = System.getenv("ATRIO_GUARDIAN_V2_WORKER_URL").orEmpty()
        require(guardianV2Url.isBlank() || allowed.matches(guardianV2Url)) {
            "ATRIO_GUARDIAN_V2_WORKER_URL invalida"
        }
        buildConfigField("String", "GUARDIAN_V2_WORKER_URL", "\"$guardianV2Url\"")
        val avatarUrl = System.getenv("ATRIO_AVATAR_WORKER_URL").orEmpty()
        require(avatarUrl.isBlank() || allowed.matches(avatarUrl)) { "ATRIO_AVATAR_WORKER_URL invalida" }
        buildConfigField("String", "AVATAR_WORKER_URL", "\"$avatarUrl\"")
    }

    signingConfigs {
        if (listOf(atrioStoreFile, atrioStorePassword, atrioKeyAlias, atrioKeyPassword)
                .all { !it.isNullOrBlank() }) {
            create("atrioRelease") {
                storeFile = file(atrioStoreFile!!)
                storePassword = atrioStorePassword!!
                keyAlias = atrioKeyAlias!!
                keyPassword = atrioKeyPassword!!
            }
        }
    }

    buildTypes {
        getByName("debug") {
            buildConfigField("boolean", "OTA_QA_LOOPBACK", atrioOtaQaLoopback.toString())
            buildConfigField("boolean", "OTA_RELEASE_PILOT_LOOPBACK", "false")
            // Instala lado a lado do app oficial: jamais substituir o Debug usual.
            if (atrioOtaQaLoopback) applicationIdSuffix = ".otalab"
            if (atrioDesignPreview) {
                // Identificador EXCLUSIVO para instalar junto ao aplicativo oficial.
                // Nao substitui nem recebe os dados de br.com.atriocatolico.
                applicationIdSuffix = ".v2preview"
            }
            // A numeração de testes aparece também dentro da aba Perfil.
            buildConfigField(
                "String", "ATRIO_VISIBLE_VERSION",
                if (atrioDesignPreview) "\"Design v2 • demonstração local\""
                else "\"$atrioDebugVersionName\""
            )
        }
        getByName("release") {
            buildConfigField("boolean", "OTA_QA_LOOPBACK", "false")
            buildConfigField("boolean", "OTA_RELEASE_PILOT_LOOPBACK", "false")
            // Modo publico com moderacao humana: nao conectar o APK ao
            // gateway Guardiao V2 nao homologado. Denuncias e painel de
            // moderacao humana no Firestore permanecem disponiveis.
            if (System.getenv("ATRIO_RELEASE_MODERATION_MODE") == "human") {
                buildConfigField("String", "GUARDIAN_V2_WORKER_URL", "\"\"")
            }
            signingConfigs.findByName("atrioRelease")?.let { signingConfig = it }
        }
        create("chatQa") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".chatqa"
            matchingFallbacks += listOf("debug")
            isDebuggable = true
            buildConfigField("boolean", "OTA_QA_LOOPBACK", "false")
            buildConfigField("boolean", "OTA_RELEASE_PILOT_LOOPBACK", "false")
            buildConfigField("String", "ATRIO_VISIBLE_VERSION", "\"Chat QA isolado\"")
            buildConfigField("String", "PUSH_RELAY_URL",
                "\"" + System.getenv("ATRIO_CHAT_QA_WORKER_URL").orEmpty() + "\"")
            buildConfigField("String", "GUARDIAN_V2_WORKER_URL", "\"\"")
            buildConfigField("String", "AVATAR_WORKER_URL", "\"\"")
        }
        create("qaGeral") {
            initWith(getByName("debug"))
            if (atrioQaGeralCelularUnsigned || atrioQaGeralCelularFunctional ||
                atrioQaGeralCelularRound43NoticeLab) signingConfig = null
            applicationIdSuffix = atrioQaGeralPackageSuffix
            matchingFallbacks += listOf("debug")
            isDebuggable = true
            buildConfigField("boolean", "OTA_QA_LOOPBACK", "false")
            buildConfigField("boolean", "OTA_RELEASE_PILOT_LOOPBACK", "false")
            buildConfigField("boolean", "ATRIO_QA_INBOX_DISCOVERY", atrioQaInboxDiscovery.toString())
            buildConfigField("boolean", "ATRIO_QA_PROFILE_V5", atrioQaProfileV5.toString())
            buildConfigField("boolean", "ATRIO_QA_PROFILE_V6", atrioQaProfileV6.toString())
            buildConfigField("boolean", "ATRIO_QA_PROFILE_V5_FUNCTIONAL", atrioQaProfileV5Functional.toString())
            buildConfigField("boolean", "ATRIO_QA_NAVIGATION_PREVIEW", atrioQaNavigationPreview.toString())
            buildConfigField("boolean", "ATRIO_QA_CELULAR_NAVIGATION", atrioQaCelularNavigation.toString())
            val qaName = if (atrioQaGeralRemote) "QA Geral · Celular" else "QA Geral offline"
            manifestPlaceholders["atrioQaGeralLabel"] = when {
                atrioQaGeralCelularPairCode.isNotEmpty() -> "Átrio QA Celular · Atualização"
                atrioQaGeralCelularPilot -> "Átrio QA Celular · Piloto local"
                atrioQaGeralCelularFunctional -> "Átrio QA Geral Celular"
                atrioQaGeralRemote -> "Átrio Católico · QA Geral Celular"
                else -> "Átrio Católico · QA Geral"
            }
            buildConfigField("String", "ATRIO_VISIBLE_VERSION", "\"$qaName\"")
            buildConfigField("boolean", "ATRIO_QA_CONVERSATION_NOTICE_LAB", atrioQaConversationNoticeLab.toString())
            buildConfigField("String", "ATRIO_QA_CONVERSATION_NOTICE_ORIGIN", "\"$atrioQaNoticeOrigin\"")
            if (atrioQaConversationNoticeLab) {
                buildConfigField("String", "ATRIO_QA_CONVERSATION_NOTICE_LAB_URL", "\"http://127.0.0.1:8092/notice\"")
            }
            buildConfigField("boolean", "ATRIO_QA_GERAL_CELULAR_PILOT", atrioQaGeralCelularPilot.toString())
            buildConfigField("String", "ATRIO_QA_SCOPED_CASE_ORIGIN", "\"" + (if (atrioQaScopedCaseLab) atrioQaScopedCaseOrigin else "") + "\"")
            buildConfigField("boolean", "ATRIO_QA_GERAL_CELULAR_RODADA", atrioQaGeralCelularRound.toString())
            if (atrioQaGeralRemote) {
                buildConfigField("boolean", "ATRIO_QA_GERAL_REMOTE", "true")
                buildConfigField("String", "ATRIO_QA_TIMELINE_ORIGIN", "\"$atrioQaTimelineOrigin\"")
                buildConfigField("boolean", "ATRIO_QA_GERAL_CELULAR_FICTICIO", atrioQaGeralCelularFicticio.toString())
                buildConfigField("boolean", "ATRIO_QA_GERAL_CELULAR_FUNCIONAL", atrioQaGeralCelularFunctional.toString())
                buildConfigField("boolean", "ATRIO_QA_GERAL_PUSH", atrioQaGeralPush.toString())
                buildConfigField("String", "ATRIO_QA_GERAL_PROJECT_ID", "\"$atrioQaGeralRemoteProject\"")
                buildConfigField("String", "ATRIO_QA_GERAL_APP_ID", "\"$atrioQaGeralRemoteAppId\"")
            }
            buildConfigField("String", "PUSH_RELAY_URL", "\"\"")
            buildConfigField("String", "GUARDIAN_V2_WORKER_URL", "\"\"")
            buildConfigField("String", "AVATAR_WORKER_URL", "\"\"")
        }
        create("perfilQa") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".perfilqa"
            matchingFallbacks += listOf("debug")
            isDebuggable = true
            buildConfigField("boolean", "OTA_QA_LOOPBACK", "false")
            buildConfigField("boolean", "OTA_RELEASE_PILOT_LOOPBACK", "false")
            buildConfigField("String", "ATRIO_VISIBLE_VERSION", "\"Perfil QA isolado\"")
            // Somente Firestore/Auth de QA; nunca relays oficiais.
            buildConfigField("String", "PUSH_RELAY_URL", "\"\"")
            buildConfigField("String", "GUARDIAN_V2_WORKER_URL", "\"\"")
            buildConfigField("String", "AVATAR_WORKER_URL", "\"\"")
        }
        create("otaPilot") {
            initWith(getByName("release"))
            // Mesmo applicationId oficial: preserva dados e sessao durante A -> B.
            // Nada de applicationIdSuffix, debug ou bypass do certificado oficial.
            isDebuggable = false
            matchingFallbacks += listOf("release")
            buildConfigField("boolean", "OTA_QA_LOOPBACK", "false")
            buildConfigField("boolean", "OTA_RELEASE_PILOT_LOOPBACK", "true")
            buildConfigField("String", "ATRIO_VISIBLE_VERSION", "\"$atrioPilotName\"")
            signingConfigs.findByName("atrioRelease")?.let { signingConfig = it }
        }
    }

    // Keep the QA image loader, dependency, and artwork out of the other build types.
    buildTypes.names.filterNot { it == "qaGeral" }.forEach { buildType ->
        sourceSets.getByName(buildType).java.srcDir("src/nonQaShop/kotlin")
    }

    if (atrioQaGeralCelularFicticio) {
        sourceSets.getByName("qaGeral").manifest.srcFile("src/qaGeral/AndroidManifest.ficticio.xml")
    } else if (atrioQaConversationNoticeLab) {
        sourceSets.getByName("qaGeral").manifest.srcFile("src/qaGeral/AndroidManifest.notices.xml")
    } else if (atrioQaNoticeOrigin.isNotEmpty()) {
        sourceSets.getByName("qaGeral").manifest.srcFile("src/qaGeral/AndroidManifest.notices.https.xml")
    } else if (atrioQaGeralPush) {
        sourceSets.getByName("qaGeral").manifest.srcFile("src/qaGeral/AndroidManifest.push.xml")
    } else if (atrioQaGeralRemote) {
        sourceSets.getByName("qaGeral").manifest.srcFile("src/qaGeral/AndroidManifest.remote.xml")
    }
    if (!atrioQaGeralRemote) {
        sourceSets.getByName("qaGeral").res.srcDir("src/qaEmulator/res")
    }
    if (atrioQaConversationNoticeLab) {
        sourceSets.getByName("androidTest").java.srcDir("src/noticeLabAndroidTest/java")
    }

    // Instrumentacao em qaGeral so com opt-in; Debug oficial permanece normal.
    testBuildType = if (atrioQaGeralBuild) "qaGeral" else "debug"

    buildFeatures { compose = true; buildConfig = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

}

// APK QA Geral desligado em builds comuns e em release.
androidComponents {
    beforeVariants(selector().withBuildType("qaGeral")) { variant ->
        variant.enable = atrioQaGeralBuild
    }
    onVariants(selector().withBuildType("qaGeral")) { variant ->
        variant.outputs.forEach { output ->
            val suffix = if (atrioQaGeralRemote || atrioQaGeralCelularRound43NoticeLab)
                "qa-geral-celular" else "qa-geral"
            val pairSuffix = if (atrioQaGeralCelularPairCode.isEmpty()) "" else "-$atrioQaGeralCelularPairCode"
            val functionalSuffix = when {
                atrioQaGeralCelularRound62 -> "-rodada-62"
                atrioQaGeralCelularRound68 -> "-rodada-68"
                atrioQaGeralCelularRound69 -> "-rodada-69"
                atrioQaGeralCelularRound70 -> "-rodada-70"
                atrioQaGeralCelularRound71 -> "-rodada-71"
                atrioQaGeralCelularRound72 -> "-rodada-72"
                atrioQaGeralCelularRound74 -> "-rodada-74"
                atrioQaGeralCelularRound75 -> "-rodada-75"
                atrioQaGeralCelularRound77 -> "-rodada-77"
                atrioQaGeralCelularRound76 -> "-rodada-76"
                atrioQaGeralCelularRound73 -> "-rodada-73"
                atrioQaGeralCelularRound67 -> "-rodada-67"
                atrioQaGeralCelularRound66 -> "-rodada-66"
                atrioQaGeralCelularRound65 -> "-rodada-65"
                atrioQaGeralCelularRound64 -> "-rodada-64"
                atrioQaGeralCelularRound63 -> "-rodada-63"
                atrioQaGeralCelularRound43 || atrioQaGeralCelularRound43Fixture ||
                    atrioQaGeralCelularRound43NoticeLab -> "-rodada-43"
                atrioQaGeralCelularRound42 -> "-rodada-42"
                atrioQaGeralCelularRound || atrioQaGeralCelularRoundFixture -> "-rodada-41"
                atrioQaGeralCelularFunctional -> "-funcional"
                else -> ""
            }
            output.versionName.set("$atrioDebugVersionName-$suffix$pairSuffix$functionalSuffix")
            val code = when {
                atrioQaGeralCelularRound62 -> 62
                atrioQaGeralCelularRound68 -> 68
                atrioQaGeralCelularRound69 -> 69
                atrioQaGeralCelularRound70 -> 70
                atrioQaGeralCelularRound71 -> 71
                atrioQaGeralCelularRound72 -> 72
                atrioQaGeralCelularRound74 -> 74
                atrioQaGeralCelularRound75 -> 75
                atrioQaGeralCelularRound77 -> 77
                atrioQaGeralCelularRound76 -> 76
                atrioQaGeralCelularRound73 -> 73
                atrioQaGeralCelularRound67 -> 67
                atrioQaGeralCelularRound66 -> 66
                atrioQaGeralCelularRound65 -> 65
                atrioQaGeralCelularRound64 -> 64
                atrioQaGeralCelularRound63 -> 63
                atrioQaGeralCelularRound43 || atrioQaGeralCelularRound43Fixture ||
                    atrioQaGeralCelularRound43NoticeLab -> 43
                atrioQaGeralCelularRound42 -> 42
                atrioQaGeralCelularRound || atrioQaGeralCelularRoundFixture -> 41
                atrioQaGeralCelularFunctional -> 40
                else -> atrioQaGeralCelularPairCode.toIntOrNull() ?: atrioDebugVersionCode
            }
            output.versionCode.set(code)
        }
    }
}

// O chat de homologacao nunca participa de builds normais.
androidComponents {
    beforeVariants(selector().withBuildType("chatQa")) { variant ->
        variant.enable = atrioChatQaBuild
    }
    onVariants(selector().withBuildType("chatQa")) { variant ->
        variant.outputs.forEach { output ->
            output.versionName.set(atrioDebugVersionName)
            output.versionCode.set(atrioDebugVersionCode)
        }
    }
}

// Variante Perfil QA desabilitada em builds comuns e release.
androidComponents {
    beforeVariants(selector().withBuildType("perfilQa")) { variant ->
        variant.enable = atrioPerfilQaBuild
    }
    onVariants(selector().withBuildType("perfilQa")) { variant ->
        variant.outputs.forEach { output ->
            output.versionName.set(atrioDebugVersionName)
            output.versionCode.set(atrioDebugVersionCode)
        }
    }
}

// Esta variante nao participa de builds comuns nem de Releases oficiais.
androidComponents {
    beforeVariants(selector().withBuildType("otaPilot")) { variant ->
        variant.enable = atrioOtaPilotEnabled
    }
    onVariants(selector().withBuildType("otaPilot")) { variant ->
        variant.outputs.forEach { output ->
            output.versionName.set(atrioPilotName)
            output.versionCode.set(atrioPilotCode)
        }
    }
}

// Alterar somente os metadados do APK Debug via API oficial de variantes AGP.
// O Android permite instalar atualizações quando versionCode cresce e a assinatura coincide.
androidComponents {
    onVariants(selector().withBuildType("debug")) { variant ->
        variant.outputs.forEach { output ->
            output.versionName.set(atrioDebugVersionName)
            output.versionCode.set(atrioDebugVersionCode)
        }
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250107")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    implementation(platform("com.google.firebase:firebase-bom:35.0.2"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.google.android.gms:play-services-base:18.11.1")
    implementation("androidx.work:work-runtime:2.11.2")
    implementation("androidx.core:core:1.16.0") // Compartilhar APK privado com instalador Android
    val composeBom = platform("androidx.compose:compose-bom:2025.12.00")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    // Custom buildType nao herda dependencies de debugImplementation.
    // A Activity sintetica e necessaria a createAndroidComposeRule<ComponentActivity>().
    add("qaGeralImplementation", "androidx.compose.ui:ui-test-manifest")
    add("qaGeralImplementation", "io.coil-kt.coil3:coil-compose:3.4.0")

    // Somente APK instrumentation de teste: nunca integra a versão publicada.
    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:core:1.6.1")
}


kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}


