package com.landenlabs.all_devpages.data

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.os.storage.StorageManager
import com.landenlabs.all_devpages.model.InfoNode
import com.landenlabs.all_devpages.model.info
import java.io.File
import java.text.DateFormat
import java.util.Date

@Suppress("DEPRECATION")
fun packagesInfo(context: Context): List<InfoNode> {
    val pm = context.packageManager
    val flags = PackageManager.GET_PERMISSIONS
    val pkgs: List<PackageInfo> = if (Build.VERSION.SDK_INT >= 33) pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(flags.toLong()))
    else pm.getInstalledPackages(flags)
    val df = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    fun node(p: PackageInfo): InfoNode {
        val ai = p.applicationInfo
        val label = ai?.loadLabel(pm)?.toString() ?: p.packageName
        return InfoNode(label, p.versionName ?: "—", children = info {
            item("Package", p.packageName)
            item("Version code", if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else p.versionCode)
            ai?.let { a ->
                item("Target SDK", a.targetSdkVersion)
                if (Build.VERSION.SDK_INT >= 24) item("Min SDK", a.minSdkVersion)
                item("UID", a.uid)
                item("Enabled", a.enabled)
                item("Debuggable", a.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0)
                if (Build.VERSION.SDK_INT >= 26) item("Category", ApplicationInfo.getCategoryTitle(context, a.category)?.toString() ?: "none")
                item("APK", a.sourceDir)
                item("APK size", bytes(File(a.sourceDir ?: "").length()))
                item("Split APKs", a.splitSourceDirs?.size ?: 0)
                item("Native libs", a.nativeLibraryDir)
            }
            item("Installed", df.format(Date(p.firstInstallTime)))
            item("Updated", df.format(Date(p.lastUpdateTime)))
            if (Build.VERSION.SDK_INT >= 30) runCatching { pm.getInstallSourceInfo(p.packageName).installingPackageName }.getOrNull()?.let { item("Installer", it) }
            val perms = p.requestedPermissions.orEmpty()
            if (perms.isNotEmpty()) group("Permissions") {
                perms.forEachIndexed { i, perm ->
                    val granted = (p.requestedPermissionsFlags?.getOrNull(i) ?: 0) and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0
                    item(perm.removePrefix("android.permission."), if (granted) "granted" else "—")
                }
            }
        })
    }
    val (system, user) = pkgs.partition { (it.applicationInfo?.flags ?: 0) and ApplicationInfo.FLAG_SYSTEM != 0 }
    return listOf(
        InfoNode("User apps", children = user.map(::node).sortedBy { it.label.lowercase() }, badge = user.size.toString()),
        InfoNode("System apps", children = system.map(::node).sortedBy { it.label.lowercase() }, badge = system.size.toString()),
    )
}

fun processInfo(context: Context): List<InfoNode> {
    val am = context.getSystemService(ActivityManager::class.java)
    val status = runCatching { File("/proc/self/status").readLines() }.getOrDefault(emptyList())
    val limits = runCatching { File("/proc/self/limits").readLines().drop(1) }.getOrDefault(emptyList())
    val mi = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }
    return info {
        group("This process") {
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
        add(InfoNode("Internal (data)", children = fs(Environment.getDataDirectory())))
        add(InfoNode("Shared storage", children = fs(Environment.getExternalStorageDirectory())))
        group("Volumes") {
            sm.storageVolumes.forEach { v ->
                item(v.getDescription(context), listOfNotNull(v.state, if (v.isPrimary) "primary" else null, if (v.isRemovable) "removable" else null, if (v.isEmulated) "emulated" else null).joinToString(" · "))
            }
        }
        group("This app") {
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
