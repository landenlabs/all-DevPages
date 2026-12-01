package com.landenlabs.all_devpages.data

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ComponentInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.ProviderInfo
import android.content.pm.ServiceInfo
import android.content.pm.SharedLibraryInfo
import android.net.Uri
import android.os.Build
import android.os.Debug
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.MediaStore
import com.landenlabs.all_devpages.model.InfoBuilder
import com.landenlabs.all_devpages.model.ActionKind
import com.landenlabs.all_devpages.model.InfoNode
import com.landenlabs.all_devpages.model.NodeAction
import com.landenlabs.all_devpages.model.SORT_NAME
import com.landenlabs.all_devpages.model.info
import java.io.File
import java.text.DateFormat
import java.util.Date

const val PKG_VERSION = "Version"
const val PKG_APK_SIZE = "Apk size"
const val PKG_INSTALLED = "Installed date"
const val PKG_UPDATED = "Updated date"
const val PKG_MIN_SDK = "Min SDK"
const val PKG_TARGET_SDK = "Target SDK"
val PACKAGE_VALUE_CHOICES = listOf(PKG_VERSION, PKG_APK_SIZE, PKG_INSTALLED, PKG_UPDATED, PKG_MIN_SDK, PKG_TARGET_SDK)
/** "Default" keeps each section's own order (name, last used, cache size). */
val PACKAGE_SORT_CHOICES = listOf("Default", SORT_NAME, PKG_APK_SIZE, PKG_INSTALLED, PKG_UPDATED, PKG_MIN_SDK, PKG_TARGET_SDK)

private fun shortDate(ms: Long): String = if (ms <= 0) "—" else java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(Date(ms))

@Suppress("DEPRECATION")
fun packagesInfo(context: Context): List<InfoNode> {
    val pm = context.packageManager
    val flags = PackageManager.GET_PERMISSIONS
    val pkgs: List<PackageInfo> = if (Build.VERSION.SDK_INT >= 33) pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(flags.toLong()))
    else pm.getInstalledPackages(flags)
    val df = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    val usageAccess = hasUsageAccess(context)
    val lastUsed: Map<String, Long> = if (!usageAccess) emptyMap() else runCatching {
        val now = System.currentTimeMillis()
        context.getSystemService(UsageStatsManager::class.java)
            .queryAndAggregateUsageStats(now - 7 * DAY_MS, now)
            .mapValues { it.value.lastTimeUsed }.filterValues { it > 0 }
    }.getOrDefault(emptyMap())

    fun node(p: PackageInfo): InfoNode {
        val ai = p.applicationInfo
        val label = ai?.loadLabel(pm)?.toString() ?: p.packageName
        val apkBytes = ai?.let { a -> (listOfNotNull(a.sourceDir) + a.splitSourceDirs.orEmpty()).sumOf { File(it).length() } } ?: 0L
        val alt = buildMap {
            put(PKG_VERSION, p.versionName ?: "—")
            put(PKG_APK_SIZE, if (apkBytes > 0) bytes(apkBytes) else "—")
            put(PKG_INSTALLED, shortDate(p.firstInstallTime))
            put(PKG_UPDATED, shortDate(p.lastUpdateTime))
            put(PKG_MIN_SDK, if (Build.VERSION.SDK_INT >= 24 && ai != null) "API ${ai.minSdkVersion}" else "—")
            put(PKG_TARGET_SDK, ai?.let { "API ${it.targetSdkVersion}" } ?: "—")
        }
        val sort = buildMap {
            put(PKG_APK_SIZE, apkBytes)
            put(PKG_INSTALLED, p.firstInstallTime)
            put(PKG_UPDATED, p.lastUpdateTime)
            if (Build.VERSION.SDK_INT >= 24 && ai != null) put(PKG_MIN_SDK, ai.minSdkVersion.toLong())
            ai?.let { put(PKG_TARGET_SDK, it.targetSdkVersion.toLong()) }
        }
        val comps = components(pm, p.packageName)
        // Only user-installed apps (and never this app) can be picked for batch uninstall.
        val selectable = ai != null && ai.flags and ApplicationInfo.FLAG_SYSTEM == 0 && p.packageName != context.packageName
        return InfoNode(label, p.versionName ?: "—", alt = alt, sort = sort, actions = appActions(pm, p.packageName), iconPkg = p.packageName,
            selectKey = p.packageName.takeIf { selectable }, children = info {
            item("Package", p.packageName)
            item("Version code", if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else p.versionCode)
            ai?.let { a ->
                item("Target SDK", a.targetSdkVersion)
                if (Build.VERSION.SDK_INT >= 24) item("Min SDK", a.minSdkVersion)
                item("UID", a.uid)
                item("Enabled", if (a.enabled) "true" else "false (${enabledState(pm, p.packageName)})")
                item("Stopped", a.flags and ApplicationInfo.FLAG_STOPPED != 0)
                item("Debuggable", a.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0)
                if (Build.VERSION.SDK_INT >= 26) item("Category", ApplicationInfo.getCategoryTitle(context, a.category)?.toString() ?: "none")
                item("APK", a.sourceDir)
                item("APK size", bytes(File(a.sourceDir ?: "").length()))
                if (!a.splitSourceDirs.isNullOrEmpty()) item("APK size incl. splits", bytes(apkBytes))
                item("Split APKs", a.splitSourceDirs?.size ?: 0)
                item("Native libs", a.nativeLibraryDir)
                a.sharedLibraryFiles?.takeIf { it.isNotEmpty() }?.let { libs -> group("Shared library files") { libs.forEach { item(File(it).name, it) } } }
            }
            item("Installed", df.format(Date(p.firstInstallTime)))
            item("Updated", df.format(Date(p.lastUpdateTime)))
            lastUsed[p.packageName]?.let { item("Last used", df.format(Date(it))) }
            if (Build.VERSION.SDK_INT >= 30) runCatching { pm.getInstallSourceInfo(p.packageName).installingPackageName }.getOrNull()?.let { item("Installer", it) }
            val perms = p.requestedPermissions.orEmpty()
            if (perms.isNotEmpty()) group("Permissions", actions = listOf(SysActions.appInfo(p.packageName))) {
                perms.forEachIndexed { i, perm ->
                    val granted = (p.requestedPermissionsFlags?.getOrNull(i) ?: 0) and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0
                    item(perm.removePrefix("android.permission."), if (granted) "granted" else "—")
                }
            }
            comps?.let { c ->
                componentGroup("Activities", p.packageName, c.activities)
                componentGroup("Services", p.packageName, c.services)
                componentGroup("Receivers", p.packageName, c.receivers)
                componentGroup("Providers", p.packageName, c.providers) { (it as? ProviderInfo)?.authority }
            }
        })
    }

    val nodes = pkgs.associate { it.packageName to node(it) }
    fun List<PackageInfo>.sortedNodes() = mapNotNull { nodes[it.packageName] }.sortedBy { it.label.lowercase() }
    val (system, user) = pkgs.partition { (it.applicationInfo?.flags ?: 0) and ApplicationInfo.FLAG_SYSTEM != 0 }
    val grantRow = if (usageAccess) null else InfoNode(
        "Usage access not granted", "tap ⋮ to grant",
        detail = "Android only shares other apps' last-used time and storage sizes with apps that have Usage access.",
        actions = usageAccessActions(context),
    )
    return listOf(
        InfoNode("User apps", children = user.sortedNodes(), badge = user.size.toString()),
        InfoNode("System apps", children = system.sortedNodes(), badge = system.size.toString()),
        runningSection(pm, nodes, lastUsed, grantRow),
        defaultAppsSection(context),
        storageSection(context, pkgs, nodes, usageAccess, grantRow),
        librariesSection(pm),
    )
}

private fun enabledState(pm: PackageManager, pkg: String): String = when (runCatching { pm.getApplicationEnabledSetting(pkg) }.getOrDefault(-1)) {
    PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> "disabled"
    PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER -> "disabled by user"
    PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED -> "disabled until used"
    else -> "manifest"
}

private const val DAY_MS = 24 * 60 * 60 * 1000L

private fun appActions(pm: PackageManager, pkg: String) = buildList {
    add(NodeAction("App info", ActionKind.APP_INFO, pkg))
    if (pm.getLaunchIntentForPackage(pkg) != null) add(NodeAction("Open app", ActionKind.LAUNCH_APP, pkg))
}

private fun usageAccessActions(context: Context) =
    listOfNotNull(SysActions.settings(context, "Grant usage access", android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS))

/** True when the user has granted this app Usage access (Settings > Special app access). */
fun hasUsageAccess(context: Context): Boolean = runCatching {
    val ops = context.getSystemService(AppOpsManager::class.java)
    @Suppress("DEPRECATION")
    val mode = if (Build.VERSION.SDK_INT >= 29) ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    else ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    if (mode == AppOpsManager.MODE_DEFAULT) context.checkSelfPermission(android.Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
    else mode == AppOpsManager.MODE_ALLOWED
}.getOrDefault(false)

private class Components(
    val activities: Array<out ComponentInfo>?, val services: Array<out ComponentInfo>?,
    val receivers: Array<out ComponentInfo>?, val providers: Array<out ComponentInfo>?,
)

/**
 * Activities / services / receivers / providers for one package. Asked for one package at a
 * time (the all-packages call can exceed the binder size limit), and one kind at a time if the
 * combined call still fails for a very large app.
 */
@Suppress("DEPRECATION")
private fun components(pm: PackageManager, pkg: String): Components? {
    fun get(f: Int): PackageInfo? = runCatching {
        if (Build.VERSION.SDK_INT >= 33) pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(f.toLong())) else pm.getPackageInfo(pkg, f)
    }.getOrNull()
    // Disabled (or "disabled until used") apps hide every component unless asked for explicitly.
    val match = PackageManager.MATCH_DISABLED_COMPONENTS or PackageManager.MATCH_DISABLED_UNTIL_USED_COMPONENTS
    val all = PackageManager.GET_ACTIVITIES or PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS or PackageManager.GET_PROVIDERS
    get(all or match)?.let { return Components(it.activities, it.services, it.receivers, it.providers) }
    return Components(get(PackageManager.GET_ACTIVITIES or match)?.activities, get(PackageManager.GET_SERVICES or match)?.services,
        get(PackageManager.GET_RECEIVERS or match)?.receivers, get(PackageManager.GET_PROVIDERS or match)?.providers)
}

private fun InfoBuilder.componentGroup(label: String, pkg: String, list: Array<out ComponentInfo>?, extra: (ComponentInfo) -> String? = { null }) {
    if (list.isNullOrEmpty()) return
    group(label) {
        list.sortedBy { it.name }.forEach { c ->
            val flags = listOfNotNull(if (c.exported) "exported" else null, if (!c.enabled) "disabled" else null)
            val perm = when (c) { is ServiceInfo -> c.permission; is ActivityInfo -> c.permission; is ProviderInfo -> c.readPermission; else -> null }
            item(
                c.name.removePrefix(pkg).ifEmpty { c.name },
                flags.joinToString(" · ").ifEmpty { "—" },
                detail = listOfNotNull(c.name, extra(c)?.let { "Authority: $it" }, perm?.let { "Permission: $it" }, c.processName?.takeIf { it != pkg }?.let { "Process: $it" }).joinToString("\n"),
            )
        }
    }
}

/**
 * Android 5.1+ only reports this app's own processes, so (like all-DevTool) "running" means
 * launchable apps that are not in the stopped state (have run since install / force stop).
 * With Usage access the list is sorted by last use and shows how long ago that was.
 */
@Suppress("DEPRECATION")
private fun runningSection(pm: PackageManager, nodes: Map<String, InfoNode>, lastUsed: Map<String, Long>, grantRow: InfoNode?): InfoNode {
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val apps = pm.queryIntentActivities(launcher, 0).map { it.activityInfo.applicationInfo }
        .filter { it.flags and ApplicationInfo.FLAG_STOPPED == 0 }.distinctBy { it.packageName }
    val now = System.currentTimeMillis()
    val kids = apps.mapNotNull { a -> nodes[a.packageName]?.let { n -> n to lastUsed[a.packageName] } }
        .sortedWith(compareByDescending<Pair<InfoNode, Long?>> { it.second ?: 0L }.thenBy { it.first.label.lowercase() })
        .map { (n, t) -> if (t == null) n else n.copy(value = duration(now - t) + " ago", alt = emptyMap()) }
    return InfoNode("Running (not stopped)", children = listOfNotNull(grantRow) + kids, badge = kids.size.toString())
}

/** Which app handles common intents by default ("Preferred" in all-DevTool). */
@Suppress("DEPRECATION")
private fun defaultAppsSection(context: Context): InfoNode {
    val pm = context.packageManager
    fun view(uri: String, type: String? = null) = Intent(Intent.ACTION_VIEW).apply {
        if (type == null) data = Uri.parse(uri) else setDataAndType(Uri.parse(uri), type)
    }
    val intents = listOf(
        "Home" to Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
        "Browser" to view("https://example.com").addCategory(Intent.CATEGORY_BROWSABLE),
        "Phone" to Intent(Intent.ACTION_DIAL, Uri.parse("tel:")),
        "SMS" to Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
        "Email" to Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")),
        "Camera" to Intent(MediaStore.ACTION_IMAGE_CAPTURE),
        "Maps" to view("geo:0,0"),
        "Contacts" to view("content://contacts/people"),
        "App store" to view("market://details?id=${context.packageName}"),
        "Images" to view("content://media/x.jpg", "image/jpeg"),
        "Video" to view("content://media/x.mp4", "video/mp4"),
        "Music" to view("content://media/x.mp3", "audio/mpeg"),
        "PDF" to view("content://media/x.pdf", "application/pdf"),
        "Text" to view("content://media/x.txt", "text/plain"),
    )
    val manage = listOfNotNull(SysActions.settings(context, "Default apps", android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
    val kids = intents.map { (label, intent) ->
        val candidates = pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        val def = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo
        // No default: Android resolves to its chooser ("android" / ResolverActivity).
        val chosen = def?.takeIf { d -> candidates.any { it.activityInfo.packageName == d.packageName && it.activityInfo.name == d.name } }
        val value = when {
            candidates.isEmpty() -> "none installed"
            chosen == null -> "ask every time"
            else -> chosen.applicationInfo.loadLabel(pm).toString()
        }
        // "" keeps the icon slot (blank) so labels line up when there is no default app.
        InfoNode(label, value, iconPkg = chosen?.packageName ?: "",
            actions = (chosen?.let { appActions(pm, it.packageName) } ?: emptyList()) + manage,
            children = info {
                chosen?.let { item("Package", it.packageName); item("Activity", it.name.removePrefix(it.packageName)) }
                item("Intent", listOfNotNull(intent.action, intent.data?.toString(), intent.type).joinToString(" · "))
                if (candidates.isNotEmpty()) group("Candidates") {
                    candidates.forEach { r -> add(InfoNode(r.loadLabel(pm).toString(), r.activityInfo.packageName, iconPkg = r.activityInfo.packageName, actions = appActions(pm, r.activityInfo.packageName))) }
                }
            })
    }
    return InfoNode("Default apps", children = kids, badge = kids.size.toString(), actions = manage)
}

/**
 * Per-app storage, largest cache first ("Cached" in all-DevTool). Android hides other apps'
 * sizes unless this app has Usage access; without it only this app is listed.
 */
private fun storageSection(context: Context, pkgs: List<PackageInfo>, nodes: Map<String, InfoNode>, usageAccess: Boolean, grantRow: InfoNode?): InfoNode {
    val ssm = context.getSystemService(StorageStatsManager::class.java)
    val user = Process.myUserHandle()
    val targets = if (usageAccess) pkgs else pkgs.filter { it.packageName == context.packageName }
    val rows = targets.mapNotNull { p ->
        val st = runCatching { ssm.queryStatsForPackage(StorageManager.UUID_DEFAULT, p.packageName, user) }.getOrNull() ?: return@mapNotNull null
        val base = nodes[p.packageName] ?: return@mapNotNull null
        st.cacheBytes to InfoNode(base.label, bytes(st.cacheBytes), iconPkg = p.packageName, actions = base.actions, selectKey = base.selectKey, sort = base.sort, children = info {
            item("Cache", bytes(st.cacheBytes))
            item("Data (incl. cache)", bytes(st.dataBytes))
            item("App", bytes(st.appBytes))
            if (Build.VERSION.SDK_INT >= 31) item("External cache", bytes(st.externalCacheBytes))
            item("Total", bytes(st.appBytes + st.dataBytes))
            item("Package", p.packageName)
        })
    }.sortedByDescending { it.first }
    val total = rows.sumOf { it.first }
    val kids = rows.map { it.second }
    return InfoNode("App storage (cache)", children = listOfNotNull(grantRow) + kids, badge = if (kids.isEmpty()) "0" else bytes(total))
}

/** Shared libraries the platform and apps provide ("Libs" in all-DevTool). */
private fun librariesSection(pm: PackageManager): InfoNode {
    val libs = runCatching { pm.getSharedLibraries(0) }.getOrDefault(emptyList())
    val types = mapOf(SharedLibraryInfo.TYPE_BUILTIN to "builtin", SharedLibraryInfo.TYPE_DYNAMIC to "dynamic", SharedLibraryInfo.TYPE_STATIC to "static") +
        (if (Build.VERSION.SDK_INT >= 33) mapOf(SharedLibraryInfo.TYPE_SDK_PACKAGE to "sdk") else emptyMap())
    val named = libs.map { it.name }.toSet()
    // getSystemSharedLibraryNames can include names getSharedLibraries leaves out.
    val extra = pm.systemSharedLibraryNames.orEmpty().filter { it !in named }
    val kids = libs.sortedBy { it.name.lowercase() }.map { l ->
        val declaring = l.declaringPackage.packageName
        InfoNode(l.name, types[l.type] ?: "type ${l.type}", children = info {
            item("Version", if (Build.VERSION.SDK_INT >= 28) l.longVersion else @Suppress("DEPRECATION") l.version)
            item("Declared by", declaring)
            val deps = runCatching { l.dependentPackages }.getOrDefault(emptyList())
            if (deps.isNotEmpty()) group("Used by") { deps.forEach { add(InfoNode(it.packageName, iconPkg = it.packageName, actions = listOf(SysActions.appInfo(it.packageName)))) } }
        }) } + extra.sorted().map { InfoNode(it, "system") }
    return InfoNode("Shared libraries", children = kids, badge = kids.size.toString())
}

fun processInfo(context: Context): List<InfoNode> {
    val am = context.getSystemService(ActivityManager::class.java)
    val status = runCatching { File("/proc/self/status").readLines() }.getOrDefault(emptyList())
    val limits = runCatching { File("/proc/self/limits").readLines().drop(1) }.getOrDefault(emptyList())
    val mi = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }
    return info {
        group("This process", actions = listOf(SysActions.appInfo(context.packageName))) {
            item("PID", Process.myPid())
            item("UID", Process.myUid())
            item("64-bit", Process.is64Bit())
            item("Process name", if (Build.VERSION.SDK_INT >= 28) android.app.Application.getProcessName() else context.packageName)
            item("Started", duration(android.os.SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()) + " ago")
            item("CPU time", duration(Process.getElapsedCpuTime()))
            item("Threads", Thread.getAllStackTraces().size)
        }
        group("Memory") {
            item("Total PSS", bytes(mi.totalPss * 1024L))
            item("Java heap", bytes((mi.getMemoryStat("summary.java-heap")?.toLongOrNull() ?: 0) * 1024))
            item("Native heap", bytes(Debug.getNativeHeapAllocatedSize()))
            item("Code", bytes((mi.getMemoryStat("summary.code")?.toLongOrNull() ?: 0) * 1024))
            item("Graphics", bytes((mi.getMemoryStat("summary.graphics")?.toLongOrNull() ?: 0) * 1024))
        }
        group("Running app processes") {
            am.runningAppProcesses?.forEach { p -> item(p.processName, "pid ${p.pid} · importance ${p.importance}") }
        }
        if (Build.VERSION.SDK_INT >= 30) group("Recent exits (this app)") {
            am.getHistoricalProcessExitReasons(null, 0, 10).forEach { r ->
                item(DateFormat.getDateTimeInstance().format(Date(r.timestamp)), "reason ${r.reason} · ${r.description ?: ""}")
            }
        }
        group("/proc/self/status") { status.forEach { l -> item(l.substringBefore(':'), l.substringAfter(':').trim()) } }
        group("/proc/self/limits") { limits.forEach { l -> item(l.take(26).trim(), l.drop(26).trim().replace(Regex("\\s+"), " ")) } }
    }
}

fun storageInfo(context: Context): List<InfoNode> {
    val sm = context.getSystemService(StorageManager::class.java)
    fun fs(path: File?): List<InfoNode> = runCatching {
        val s = StatFs(path!!.path)
        info {
            item("Path", path.path)
            item("Total", bytes(s.totalBytes))
            item("Free", bytes(s.availableBytes))
            item("Used", "${bytes(s.totalBytes - s.availableBytes)} (${pct((s.totalBytes - s.availableBytes) / s.totalBytes.toFloat())})")
            item("Block size", bytes(s.blockSizeLong))
        }
    }.getOrElse { listOf(InfoNode("Unavailable", it.javaClass.simpleName)) }
    fun dirSize(f: File): Long = if (f.isFile) f.length() else f.listFiles()?.sumOf { dirSize(it) } ?: 0
    return info {
        add(InfoNode("Internal (data)", children = fs(Environment.getDataDirectory()), actions = SysActions.storage(context)))
        add(InfoNode("Shared storage", children = fs(Environment.getExternalStorageDirectory()), actions = SysActions.storage(context)))
        group("Volumes", actions = SysActions.storage(context)) {
            sm.storageVolumes.forEach { v ->
                item(v.getDescription(context), actions = if (v.isRemovable) SysActions.memoryCard(context) else SysActions.storage(context), value = listOfNotNull(v.state, if (v.isPrimary) "primary" else null, if (v.isRemovable) "removable" else null, if (v.isEmulated) "emulated" else null).joinToString(" · "))
            }
        }
        group("This app", actions = listOf(SysActions.appInfo(context.packageName))) {
            item("Files dir", context.filesDir.path)
            item("Files size", bytes(dirSize(context.filesDir)))
            item("Cache dir", context.cacheDir.path)
            item("Cache size", bytes(dirSize(context.cacheDir)))
            item("Cache quota", runCatching { bytes(sm.getCacheQuotaBytes(sm.getUuidForPath(context.cacheDir))) }.getOrDefault("—"))
            context.getExternalFilesDirs(null).forEachIndexed { i, d -> item("External files $i", d?.path) }
        }
        group("Environment") {
            item("External storage state", Environment.getExternalStorageState())
            item("Emulated", Environment.isExternalStorageEmulated())
            item("Removable", Environment.isExternalStorageRemovable())
            item("Root", Environment.getRootDirectory().path)
            item("Downloads", Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).path)
        }
    }
}
