package com.example.desktop

import com.example.core.i18n.AppLanguage
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes
import java.util.Locale

data class DesktopSetupStrings(
    val title: String,
    val heroHeading: String,
    val heroDesc: String,
    val stepWelcome: String,
    val stepConfig: String,
    val stepLocation: String,
    val stepInstalling: String,
    val stepDone: String,
    val btnNext: String,
    val btnBack: String,
    val btnInstallNow: String,
    val btnBrowse: String,
    val btnClose: String,
    val btnLaunchFinish: String,
    val initialHeading: String,
    val ownerLabel: String,
    val starterTripOpt: String,
    val glassLight: String,
    val glassDark: String,
    val optDesktopIcon: String,
    val optStartMenu: String,
    val optRegistryUninstall: String,
    val optLaunchAfter: String,
    val doneHeading: String,
    val uninstallTitle: String,
    val uninstallPrompt: String,
    val configSavedHint: String
)

object DesktopSetupI18n {

    fun stringsFor(language: AppLanguage): DesktopSetupStrings {
        fun p(
            ja: String,
            en: String,
            zhCn: String,
            zhTw: String,
            ko: String,
            es: String,
            fr: String,
            de: String,
            pt: String
        ): String = when (AppLanguage.resolveEffective(language)) {
            AppLanguage.JA -> ja
            AppLanguage.EN -> en
            AppLanguage.ZH_CN -> zhCn
            AppLanguage.ZH_TW -> zhTw
            AppLanguage.KO -> ko
            AppLanguage.ES -> es
            AppLanguage.FR -> fr
            AppLanguage.DE -> de
            AppLanguage.PT -> pt
            AppLanguage.SYSTEM -> en
        }

        return DesktopSetupStrings(
            title = p(
                "Family Travel Planner セットアップ",
                "Family Travel Planner Setup",
                "Family Travel Planner 安装向导",
                "Family Travel Planner 安裝精靈",
                "Family Travel Planner 설치",
                "Instalador de Family Travel Planner",
                "Installation Family Travel Planner",
                "Family Travel Planner Setup",
                "Instalador Family Travel Planner"
            ),
            heroHeading = p(
                "Androidと同じCompose M3E × Liquid Glass体験をPCでも。",
                "Identical Compose M3E & Liquid Glass Workspace on PC.",
                "在电脑端同步体验与 Android 一致的 Compose M3E × 液态玻璃空间。",
                "在電腦端同步體驗與 Android 一致的 Compose M3E × 液態玻璃空間。",
                "Android와 동일한 Compose M3E × 리퀴드 글래스 경험을 PC에서도.",
                "Misma experiencia Compose M3E y Liquid Glass que en Android.",
                "Même expérience Compose M3E et Liquid Glass que sur Android.",
                "Dasselbe Compose-M3E- & Liquid-Glass-Erlebnis wie auf Android.",
                "Mesma experiência Compose M3E e Liquid Glass do Android no PC."
            ),
            heroDesc = p(
                "Kotlin Multiplatform と Compose Multiplatform により、全画面・全ミニゲーム・旅のしおり印刷・9言語をAndroid版と共通エンジンで動作させます。",
                "Powered by Kotlin Multiplatform and Compose Multiplatform with shared screens, Shiori booklet studio, mini-games, and 9 languages.",
                "基于 Kotlin Multiplatform 与 Compose Multiplatform 构建，桌面端与 Android 共用完整界面、旅行手册工坊与多语言引擎。",
                "基於 Kotlin Multiplatform 與 Compose Multiplatform 建置，桌面端與 Android 共用完整介面、旅行手冊工坊與多語言引擎。",
                "Kotlin Multiplatform & Compose Multiplatform 기반으로 모든 화면, 책자 스튜디오, 미니게임 및 9개 언어를 그대로 제공합니다.",
                "Basado en Kotlin Multiplatform y Compose Multiplatform con todas las pantallas, folletos y 9 idiomas compartidos.",
                "Propulsé par Kotlin Multiplatform et Compose Multiplatform avec écrans partagés, livrets et 9 langues.",
                "Basierend auf Kotlin Multiplatform & Compose Multiplatform mit identischen Screens, Broschürenstudio und 9 Sprachen.",
                "Com Kotlin Multiplatform e Compose Multiplatform para compartilhar telas, livretos e 9 idiomas."
            ),
            stepWelcome = p("ようこそ", "Welcome", "欢迎", "歡迎", "시작", "Inicio", "Bienvenue", "Willkommen", "Início"),
            stepConfig = p("初期設定", "Configure", "初始设置", "初始設定", "초기 설정", "Ajuste", "Configuration", "Einrichten", "Ajuste"),
            stepLocation = p("導入先", "Location", "安装位置", "安裝位置", "설치 경로", "Ubicación", "Dossier", "Speicherort", "Local"),
            stepInstalling = p("導入中", "Installing", "正在安装", "正在安裝", "설치 중", "Instalando", "Installation", "Installiere", "Instalando"),
            stepDone = p("完了", "Done", "完成", "完成", "완료", "Listo", "Terminé", "Fertig", "Concluído"),
            btnNext = p("次へ進む", "Continue", "下一步", "下一步", "다음", "Continuar", "Continuer", "Weiter", "Continuar"),
            btnBack = p("戻る", "Back", "返回", "返回", "이전", "Atrás", "Retour", "Zurück", "Voltar"),
            btnInstallNow = p("今すぐインストール", "Install Now", "立即安装", "立即安裝", "지금 설치", "Instalar ahora", "Installer", "Jetzt installieren", "Instalar agora"),
            btnBrowse = p("参照...", "Browse...", "浏览...", "瀏覽...", "찾아보기...", "Examinar...", "Parcourir...", "Durchsuchen...", "Procurar..."),
            btnClose = p("閉じる", "Close", "关闭", "關閉", "닫기", "Cerrar", "Fermer", "Schließen", "Fechar"),
            btnLaunchFinish = p("起動して完了", "Launch & Finish", "启动并完成", "啟動並完成", "실행 및 완료", "Iniciar y finalizar", "Lancer et terminer", "Starten & Beenden", "Iniciar e concluir"),
            initialHeading = p("初回ワークスペース設定", "Workspace Configuration", "工作区初始配置", "工作區初始設定", "초기 작업 공간 설정", "Configuración inicial", "Configuration initiale", "Arbeitsbereich einrichten", "Configuração inicial"),
            ownerLabel = p("代表者・リーダー名", "Lead Traveler Name", "领队名称", "領隊名稱", "대표 여행자 이름", "Nombre principal", "Nom principal", "Hauptperson", "Nome principal"),
            starterTripOpt = p("サンプル旅行プランを作成する", "Include starter family trip", "创建示例旅行行程", "建立範例旅行行程", "샘플 가족 여행 일정 만들기", "Crear itinerario inicial", "Créer un voyage d'exemple", "Beispielreise anlegen", "Criar roteiro inicial"),
            glassLight = p("ライトグラス", "Light Glass", "浅色玻璃", "淺色玻璃", "라이트 글래스", "Cristal claro", "Verre clair", "Helles Glas", "Vidro claro"),
            glassDark = p("ダークグラス", "Dark Glass", "深色玻璃", "深色玻璃", "다크 글래스", "Cristal oscuro", "Verre sombre", "Dunkles Glas", "Vidro escuro"),
            optDesktopIcon = p("デスクトップにショートカットを作成", "Create Desktop shortcut", "创建桌面快捷方式", "建立桌面捷徑", "바탕 화면 바로 가기 만들기", "Crear acceso directo", "Raccourci Bureau", "Desktop-Verknüpfung erstellen", "Atalho na Área de Trabalho"),
            optStartMenu = p("スタートメニューに登録", "Add to Start Menu", "添加到开始菜单", "新增至開始功能表", "시작 메뉴에 등록", "Añadir al Menú Inicio", "Ajouter au menu Démarrer", "Zum Startmenü hinzufügen", "Adicionar ao Menu Iniciar"),
            optRegistryUninstall = p("Windows インストール済みアプリへ登録", "Register in Windows Installed Apps", "注册到 Windows 已安装应用列表", "註冊至 Windows 已安裝應用程式", "Windows 설치된 앱 목록에 등록", "Registrar en Windows", "Inscrire dans Windows", "In Windows Apps registrieren", "Registrar no Windows"),
            optLaunchAfter = p("完了後にアプリを起動", "Launch app after setup", "安装完成后启动应用", "安裝完成後啟動程式", "완료 후 앱 실행", "Iniciar al finalizar", "Lancer après installation", "App danach starten", "Iniciar ao concluir"),
            doneHeading = p("インストールが完了しました！", "Installation Complete!", "安装完成！", "安裝完成！", "설치 완료!", "¡Instalación completada!", "Installation terminée !", "Installation abgeschlossen!", "Instalação concluída!"),
            uninstallTitle = p("アンインストール", "Uninstall", "卸载", "解除安裝", "제거", "Desinstalar", "Désinstaller", "Deinstallieren", "Desinstalar"),
            uninstallPrompt = p(
                "プログラム本体とショートカットを削除します。旅行データは安全に保持されます。",
                "Remove application binaries and shortcuts? Your saved trips remain safe.",
                "将移除程序文件与快捷方式，您的旅行数据会被安全保留。",
                "將移除程式檔案與捷徑，您的旅行資料會安全保留。",
                "앱 바이너리와 바로 가기를 제거할까요? 저장된 여행 데이터는 유지됩니다.",
                "¿Eliminar archivos de programa y accesos directos? Tus viajes se conservan.",
                "Supprimer les fichiers du programme ? Vos voyages restent conservés.",
                "Programmdateien und Verknüpfungen entfernen? Ihre Reisen bleiben erhalten.",
                "Remover arquivos do programa e atalhos? Suas viagens permanecem salvas."
            ),
            configSavedHint = p(
                "この設定はデスクトップ設定ファイルに保存され、起動時から適用されます。",
                "Saved into workspace preferences for first launch.",
                "设置将写入工作区配置文件并立即生效。",
                "設定將寫入工作區設定檔並立即生效。",
                "설정이 작업 공간 구성 파일에 즉시 저장됩니다.",
                "Se guarda en las preferencias iniciales.",
                "Enregistré dans les préférences de l'espace de travail.",
                "Wird in den Arbeitsbereichseinstellungen gespeichert.",
                "Salvo nas preferências do espaço de trabalho."
            )
        )
    }
}

object DesktopInstallerOps {

    fun defaultInstallDir(): Path {
        val localAppData = System.getenv("LOCALAPPDATA")?.takeIf { it.isNotBlank() }
        return if (localAppData != null) {
            Path.of(localAppData, "Programs", "FamilyTravelPlanner")
        } else {
            Path.of(System.getProperty("user.home", "."), "FamilyTravelPlanner")
        }
    }

    fun detectOwnAppImageDir(): Path {
        val loc = runCatching {
            Path.of(DesktopInstallerOps::class.java.protectionDomain.codeSource.location.toURI())
        }.getOrNull() ?: return Path.of(".")
        val cur = if (Files.isRegularFile(loc)) loc.parent else loc
        return if (cur?.fileName?.toString().equals("app", ignoreCase = true)) {
            cur.parent ?: cur
        } else {
            cur ?: Path.of(".")
        }
    }

    fun isWindows(): Boolean =
        System.getProperty("os.name", "").lowercase(Locale.ROOT).contains("win")

    private const val UNINSTALL_KEY = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\FamilyTravelPlanner"

    /** Where the app was installed to before, if it is still there. */
    fun installedDir(): Path? =
        if (!isWindows()) null else listOfNotNull(registeredDir(), defaultInstallDir()).firstOrNull(DesktopUpdater::isInstalledIn)

    /** What Windows has written down as the place of the app. */
    fun registeredDir(): Path? {
        if (!isWindows()) return null
        val line = runCatching {
            val asked = ProcessBuilder("reg", "query", UNINSTALL_KEY, "/v", "InstallLocation").redirectErrorStream(true).start()
            // The console speaks the code page of the country, not UTF-8.
            asked.inputStream.bufferedReader(java.nio.charset.Charset.forName(System.getProperty("native.encoding", "UTF-8"))).readText()
        }.getOrNull().orEmpty().lines().firstOrNull { "REG_SZ" in it }
        return line?.substringAfter("REG_SZ")?.trim()?.takeIf { it.isNotEmpty() }?.let { runCatching { Path.of(it) }.getOrNull() }
    }

    /** The whole of [sourceDir] over an app that no longer runs, with nothing left of the version before. */
    fun replaceInstalled(
        sourceDir: Path,
        targetDir: Path,
        waitMs: Long,
        onProgress: (percent: Int, currentFile: String) -> Unit
    ): Long {
        // Looked at before the first file is touched: half a new version would not start.
        if (!DesktopUpdater.waitUntilClosed(targetDir, waitMs)) {
            throw IOException("家族旅行プランナーがまだ開いています。閉じてから、もう一度押してください")
        }
        fun size(dir: Path): Long = if (!Files.isDirectory(dir)) 0L else Files.walk(dir).use { all ->
            all.filter { Files.isRegularFile(it) }.mapToLong { Files.size(it) }.sum()
        }
        Files.createDirectories(targetDir)
        val room = Files.getFileStore(targetDir).usableSpace + size(targetDir.resolve("app")) + size(targetDir.resolve("runtime"))
        if (room < size(sourceDir) + 64L * 1024 * 1024) throw IOException("空き容量が足りません")
        val bytes = performDirectoryInstall(sourceDir, targetDir, onProgress)
        DesktopUpdater.removeLeftovers(sourceDir, targetDir)
        return bytes
    }

    fun performDirectoryInstall(
        sourceDir: Path,
        targetDir: Path,
        onProgress: (percent: Int, currentFile: String) -> Unit
    ): Long {
        if (!Files.isDirectory(sourceDir)) {
            throw IOException("Source directory not found: $sourceDir")
        }
        val files = mutableListOf<Path>()
        var totalBytes = 0L
        Files.walkFileTree(sourceDir, object : SimpleFileVisitor<Path>() {
            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                files.add(file)
                totalBytes += maxOf(1L, attrs.size())
                return FileVisitResult.CONTINUE
            }
        })
        Files.createDirectories(targetDir)
        var copiedBytes = 0L
        val count = maxOf(1, files.size)
        files.forEachIndexed { idx, src ->
            val rel = sourceDir.relativize(src)
            val dst = targetDir.resolve(rel)
            dst.parent?.let { Files.createDirectories(it) }
            Files.copy(src, dst, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES)
            copiedBytes += maxOf(1L, Files.size(src))
            val pct = if (totalBytes > 0L) {
                minOf(100, ((copiedBytes * 100.0) / totalBytes).toInt())
            } else {
                minOf(100, (((idx + 1) * 100.0) / count).toInt())
            }
            onProgress(pct, rel.toString())
        }
        return copiedBytes
    }

    fun registerWindowsIntegration(
        installDir: Path,
        createDesktopShortcut: Boolean,
        createStartMenuShortcut: Boolean,
        registerUninstall: Boolean,
        estKb: Long,
        version: String
    ) {
        if (!isWindows()) return
        val exePath = installDir.resolve("FamilyTravelPlanner.exe")
        val setupExePath = installDir.resolve("FamilyTravelPlannerSetup.exe")
        if (createDesktopShortcut) {
            val lnk = Path.of(System.getProperty("user.home", "."), "Desktop", "Family Travel Planner.lnk")
            createWindowsShortcut(lnk, exePath, installDir, version)
        }
        if (createStartMenuShortcut) {
            val appData = System.getenv("APPDATA")?.takeIf { it.isNotBlank() }
            if (appData != null) {
                val smDir = Path.of(appData, "Microsoft", "Windows", "Start Menu", "Programs", "Family Travel Planner")
                Files.createDirectories(smDir)
                createWindowsShortcut(smDir.resolve("Family Travel Planner.lnk"), exePath, installDir, version)
            }
        }
        if (registerUninstall) {
            val key = UNINSTALL_KEY
            regAdd(key, "DisplayName", "REG_SZ", "Family Travel Planner")
            regAdd(key, "DisplayVersion", "REG_SZ", version)
            regAdd(key, "Publisher", "REG_SZ", "Family Travel Planner")
            regAdd(key, "DisplayIcon", "REG_SZ", exePath.toAbsolutePath().toString())
            regAdd(key, "InstallLocation", "REG_SZ", installDir.toAbsolutePath().toString())
            val installPathStr = installDir.toAbsolutePath().toString()
            regAdd(
                key,
                "UninstallString",
                "REG_SZ",
                "\"${setupExePath.toAbsolutePath()}\" --uninstall --source-dir \"$installPathStr\""
            )
            regAdd(key, "EstimatedSize", "REG_DWORD", estKb.toString())
            regAdd(key, "NoModify", "REG_DWORD", "1")
            regAdd(key, "NoRepair", "REG_DWORD", "1")
        }
    }

    fun performUninstall(sourceDir: Path) {
        if (!isWindows()) return
        runCatching {
            Files.deleteIfExists(Path.of(System.getProperty("user.home", "."), "Desktop", "Family Travel Planner.lnk"))
            val appData = System.getenv("APPDATA")?.takeIf { it.isNotBlank() }
            if (appData != null) {
                val smDir = Path.of(appData, "Microsoft", "Windows", "Start Menu", "Programs", "Family Travel Planner")
                Files.deleteIfExists(smDir.resolve("Family Travel Planner.lnk"))
                Files.deleteIfExists(smDir)
            }
            ProcessBuilder(
                "reg", "delete",
                UNINSTALL_KEY, "/f"
            ).start().waitFor()
            val dirStr = sourceDir.toAbsolutePath().toString()
            ProcessBuilder("cmd", "/c", "timeout /t 2 /nobreak >nul & rmdir /s /q \"$dirStr\"").start()
        }
    }

    private fun createWindowsShortcut(lnkPath: Path, targetExe: Path, workDir: Path, version: String) {
        runCatching {
            val esc = { s: String -> s.replace("'", "''") }
            val ps = "\$ws = New-Object -ComObject WScript.Shell; " +
                "\$s = \$ws.CreateShortcut('${esc(lnkPath.toAbsolutePath().toString())}'); " +
                "\$s.TargetPath = '${esc(targetExe.toAbsolutePath().toString())}'; " +
                "\$s.WorkingDirectory = '${esc(workDir.toAbsolutePath().toString())}'; " +
                "\$s.IconLocation = '${esc(targetExe.toAbsolutePath().toString())},0'; " +
                "\$s.Description = 'Family Travel Planner v${esc(version)}'; \$s.Save()"
            ProcessBuilder("powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-Command", ps).start().waitFor()
        }
    }

    private fun regAdd(key: String, name: String, type: String, value: String) {
        runCatching {
            ProcessBuilder("reg", "add", key, "/v", name, "/t", type, "/d", value, "/f").start().waitFor()
        }
    }
}
