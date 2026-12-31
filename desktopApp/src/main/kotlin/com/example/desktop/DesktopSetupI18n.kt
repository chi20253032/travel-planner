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
                "家族旅行プランナーを入れる",
                "Family Travel Planner Setup",
                "安装家庭旅行规划",
                "安裝家庭旅行規劃",
                "가족 여행 플래너 설치",
                "Instalar Family Travel Planner",
                "Installer Family Travel Planner",
                "Family Travel Planner installieren",
                "Instalar o Family Travel Planner"
            ),
            heroHeading = p(
                "家族の旅行を、パソコンでも。",
                "Your family's trips, on the computer too.",
                "家人的旅行，电脑上也能用。",
                "家人的旅行，電腦上也能用。",
                "가족 여행을 컴퓨터에서도.",
                "Los viajes de tu familia, también en el ordenador.",
                "Les voyages de la famille, aussi sur l'ordinateur.",
                "Die Reisen der Familie, auch am Computer.",
                "As viagens da família, também no computador."
            ),
            heroDesc = p(
                "予定・持ち物・お金・しおりを、スマホと同じ画面で使えます。ゲームも入っています。",
                "Plans, packing, money and the booklet on the same screens as on the phone, games included.",
                "行程、行李、费用和旅行手册，与手机上的画面相同，还有小游戏。",
                "行程、行李、費用和旅行手冊，與手機上的畫面相同，還有小遊戲。",
                "일정, 준비물, 비용, 여행 책자를 휴대폰과 같은 화면으로 쓸 수 있습니다. 게임도 있습니다.",
                "Planes, equipaje, gastos y folleto en las mismas pantallas que en el móvil, juegos incluidos.",
                "Programme, bagages, dépenses et livret sur les mêmes écrans que sur le téléphone, jeux compris.",
                "Pläne, Packliste, Geld und Reiseheft auf denselben Bildschirmen wie auf dem Handy, Spiele inklusive.",
                "Planos, bagagem, gastos e livreto nas mesmas telas do celular, jogos incluídos."
            ),
            stepWelcome = p("ようこそ", "Welcome", "欢迎", "歡迎", "시작", "Inicio", "Bienvenue", "Willkommen", "Início"),
            stepConfig = p("初期設定", "Configure", "初始设置", "初始設定", "초기 설정", "Ajuste", "Configuration", "Einrichten", "Ajuste"),
            stepLocation = p("入れる場所", "Location", "安装位置", "安裝位置", "설치 경로", "Ubicación", "Dossier", "Speicherort", "Local"),
            stepInstalling = p("入れています", "Installing", "正在安装", "正在安裝", "설치 중", "Instalando", "Installation", "Installiere", "Instalando"),
            stepDone = p("完了", "Done", "完成", "完成", "완료", "Listo", "Terminé", "Fertig", "Concluído"),
            btnNext = p("次へ進む", "Continue", "下一步", "下一步", "다음", "Continuar", "Continuer", "Weiter", "Continuar"),
            btnBack = p("戻る", "Back", "返回", "返回", "이전", "Atrás", "Retour", "Zurück", "Voltar"),
            btnInstallNow = p("入れる", "Install Now", "立即安装", "立即安裝", "지금 설치", "Instalar ahora", "Installer", "Jetzt installieren", "Instalar agora"),
            btnBrowse = p("参照...", "Browse...", "浏览...", "瀏覽...", "찾아보기...", "Examinar...", "Parcourir...", "Durchsuchen...", "Procurar..."),
            btnClose = p("閉じる", "Close", "关闭", "關閉", "닫기", "Cerrar", "Fermer", "Schließen", "Fechar"),
            btnLaunchFinish = p("アプリを開く", "Launch & Finish", "启动并完成", "啟動並完成", "실행 및 완료", "Iniciar y finalizar", "Lancer et terminer", "Starten & Beenden", "Iniciar e concluir"),
            initialHeading = p("はじめの設定", "Workspace Configuration", "工作区初始配置", "工作區初始設定", "초기 작업 공간 설정", "Configuración inicial", "Configuration initiale", "Arbeitsbereich einrichten", "Configuração inicial"),
            ownerLabel = p("あなたの名前", "Lead Traveler Name", "领队名称", "領隊名稱", "대표 여행자 이름", "Nombre principal", "Nom principal", "Hauptperson", "Nome principal"),
            starterTripOpt = p("見本の旅行を1つ入れておく", "Include starter family trip", "创建示例旅行行程", "建立範例旅行行程", "샘플 가족 여행 일정 만들기", "Crear itinerario inicial", "Créer un voyage d'exemple", "Beispielreise anlegen", "Criar roteiro inicial"),
            glassLight = p("明るい", "Light Glass", "浅色玻璃", "淺色玻璃", "라이트 글래스", "Cristal claro", "Verre clair", "Helles Glas", "Vidro claro"),
            glassDark = p("暗い", "Dark Glass", "深色玻璃", "深色玻璃", "다크 글래스", "Cristal oscuro", "Verre sombre", "Dunkles Glas", "Vidro escuro"),
            optDesktopIcon = p("デスクトップにショートカットを作成", "Create Desktop shortcut", "创建桌面快捷方式", "建立桌面捷徑", "바탕 화면 바로 가기 만들기", "Crear acceso directo", "Raccourci Bureau", "Desktop-Verknüpfung erstellen", "Atalho na Área de Trabalho"),
            optStartMenu = p("スタートメニューに登録", "Add to Start Menu", "添加到开始菜单", "新增至開始功能表", "시작 메뉴에 등록", "Añadir al Menú Inicio", "Ajouter au menu Démarrer", "Zum Startmenü hinzufügen", "Adicionar ao Menu Iniciar"),
            optRegistryUninstall = p("Windowsの「インストールされているアプリ」にのせる", "Register in Windows Installed Apps", "注册到 Windows 已安装应用列表", "註冊至 Windows 已安裝應用程式", "Windows 설치된 앱 목록에 등록", "Registrar en Windows", "Inscrire dans Windows", "In Windows Apps registrieren", "Registrar no Windows"),
            optLaunchAfter = p("終わったらアプリを開く", "Launch app after setup", "安装完成后启动应用", "安裝完成後啟動程式", "완료 후 앱 실행", "Iniciar al finalizar", "Lancer après installation", "App danach starten", "Iniciar ao concluir"),
            doneHeading = p("アプリが入りました！", "Installation Complete!", "安装完成！", "安裝完成！", "설치 완료!", "¡Instalación completada!", "Installation terminée !", "Installation abgeschlossen!", "Instalação concluída!"),
            uninstallTitle = p("アンインストール", "Uninstall", "卸载", "解除安裝", "제거", "Desinstalar", "Désinstaller", "Deinstallieren", "Desinstalar"),
            uninstallPrompt = p(
                "アプリとショートカットを消します。旅行の予定や写真は残ります。",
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
                "あとから、アプリの設定でいつでも変えられます。",
                "You can change this in the app at any time.",
                "以后可以随时在应用的设置中更改。",
                "之後可以隨時在應用程式的設定中更改。",
                "나중에 앱 설정에서 언제든지 바꿀 수 있습니다.",
                "Puedes cambiarlo en la app cuando quieras.",
                "Vous pourrez le changer dans l'application à tout moment.",
                "Lässt sich später jederzeit in der App ändern.",
                "Você pode mudar isso no app quando quiser."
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
