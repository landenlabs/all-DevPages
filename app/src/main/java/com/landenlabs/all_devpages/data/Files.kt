package com.landenlabs.all_devpages.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.Settings
import android.system.Os
import android.system.OsConstants
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import java.util.Locale

// ---- Access ----------------------------------------------------------------------------------

enum class FileAccess { ALL_FILES, LEGACY_GRANTED, LIMITED }

fun fileAccess(context: Context): FileAccess = when {
    Build.VERSION.SDK_INT >= 30 -> if (Environment.isExternalStorageManager()) FileAccess.ALL_FILES else FileAccess.LIMITED
    ContextCompat.checkSelfPermission(context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED -> FileAccess.LEGACY_GRANTED
    else -> FileAccess.LIMITED
}

/** Intent to the system "All files access" switch for this app (Android 11+). */
fun allFilesAccessIntent(context: Context): Intent =
    Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))

// ---- Locations -------------------------------------------------------------------------------

enum class LocationGroup(val title: String) { STORAGE("Storage"), FOLDERS("Folders"), APP("This app"), SYSTEM("System"), BOOKMARKS("Bookmarks") }

data class FileLocation(val name: String, val path: String, val group: LocationGroup, val kind: FileKind = FileKind.FOLDER) {
    val free: Long? get() = runCatching { StatFs(path).availableBytes }.getOrNull()
    val total: Long? get() = runCatching { StatFs(path).totalBytes }.getOrNull()
}

fun fileLocations(context: Context, bookmarks: List<String>): List<FileLocation> {
    val ext = Environment.getExternalStorageDirectory()
    val out = mutableListOf(FileLocation("Internal storage", ext.path, LocationGroup.STORAGE, FileKind.STORAGE))
    val sm = context.getSystemService(StorageManager::class.java)
    sm.storageVolumes.filter { !it.isPrimary }.forEach { v ->
        val dir = if (Build.VERSION.SDK_INT >= 30) v.directory else null
        dir?.let { out += FileLocation(v.getDescription(context), it.path, LocationGroup.STORAGE, FileKind.STORAGE) }
    }
    listOf(
        "Download" to Environment.DIRECTORY_DOWNLOADS, "DCIM" to Environment.DIRECTORY_DCIM,
        "Pictures" to Environment.DIRECTORY_PICTURES, "Documents" to Environment.DIRECTORY_DOCUMENTS,
        "Movies" to Environment.DIRECTORY_MOVIES, "Music" to Environment.DIRECTORY_MUSIC,
    ).forEach { (n, d) -> out += FileLocation(n, File(ext, d).path, LocationGroup.FOLDERS) }
    out += FileLocation("App files", context.filesDir.path, LocationGroup.APP)
    out += FileLocation("App cache", context.cacheDir.path, LocationGroup.APP)
    context.getExternalFilesDir(null)?.let { out += FileLocation("App external", it.path, LocationGroup.APP) }
    out += FileLocation("App data root", context.dataDir.path, LocationGroup.APP)
    out += FileLocation("Root /", "/", LocationGroup.SYSTEM)
    out += FileLocation("/system", "/system", LocationGroup.SYSTEM)
    out += FileLocation("/vendor", "/vendor", LocationGroup.SYSTEM)
    out += FileLocation("/proc", "/proc", LocationGroup.SYSTEM)
    bookmarks.forEach { out += FileLocation(File(it).name.ifEmpty { it }, it, LocationGroup.BOOKMARKS) }
    return out
}

// ---- Entries ---------------------------------------------------------------------------------

enum class FileKind { FOLDER, STORAGE, IMAGE, VIDEO, AUDIO, TEXT, PDF, APK, ARCHIVE, OTHER }

private val textExt = setOf("txt", "log", "md", "json", "xml", "csv", "html", "htm", "kt", "java", "gradle", "kts", "properties", "prop", "conf", "cfg", "ini", "sh", "csh", "yml", "yaml", "toml", "rc", "c", "h", "cpp", "py", "js", "ts", "css")
private val archiveExt = setOf("zip", "jar", "aar", "gz", "tgz", "tar", "7z", "rar", "xz", "bz2")

fun mimeOf(name: String): String? {
    val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
    return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: if (ext in textExt) "text/plain" else null
}

fun kindOf(file: File, isDir: Boolean): FileKind {
    if (isDir) return FileKind.FOLDER
    val ext = file.extension.lowercase(Locale.US)
    val mime = mimeOf(file.name).orEmpty()
    return when {
        ext == "apk" || ext == "apks" -> FileKind.APK
        ext == "pdf" -> FileKind.PDF
        ext in archiveExt -> FileKind.ARCHIVE
        ext in textExt || mime.startsWith("text/") -> FileKind.TEXT
        mime.startsWith("image/") -> FileKind.IMAGE
        mime.startsWith("video/") -> FileKind.VIDEO
        mime.startsWith("audio/") -> FileKind.AUDIO
        else -> FileKind.OTHER
    }
}

data class FileEntry(
    val file: File,
    val isDir: Boolean,
    val size: Long,
    val modified: Long,
    val childCount: Int?,
    val kind: FileKind,
    val isLink: Boolean,
    val readable: Boolean,
) {
    val name: String get() = file.name.ifEmpty { file.path }
    val hidden: Boolean get() = name.startsWith(".")
}

private fun isSymlink(f: File) = runCatching { OsConstants.S_ISLNK(Os.lstat(f.path).st_mode) }.getOrDefault(false)

fun entryOf(f: File, countChildren: Boolean = true): FileEntry {
    val dir = f.isDirectory
    return FileEntry(
        file = f, isDir = dir, size = if (dir) 0 else f.length(), modified = f.lastModified(),
        childCount = if (dir && countChildren) f.list()?.size else null,
        kind = kindOf(f, dir), isLink = isSymlink(f), readable = f.canRead(),
    )
}

sealed interface DirListing {
    data class Ok(val dir: File, val entries: List<FileEntry>, val hiddenCount: Int, val note: String? = null) : DirListing
    data class Denied(val dir: File, val reason: String, val fix: DenyFix?) : DirListing
}

enum class DenyFix { GRANT_ALL_FILES }

fun listDir(context: Context, dir: File, showHidden: Boolean): DirListing {
    val names = dir.listFiles()
    if (names == null && dir.path == "/") {
        // SELinux blocks readdir on "/", but stat() on known children still works.
        val known = listOf("acct", "apex", "bin", "cache", "config", "d", "data", "data_mirror", "debug_ramdisk", "dev", "etc",
            "linkerconfig", "metadata", "mnt", "odm", "odm_dlkm", "oem", "postinstall", "proc", "product", "sdcard", "second_stage_resources",
            "storage", "sys", "system", "system_dlkm", "system_ext", "vendor", "vendor_dlkm")
        val found = known.map { File("/", it) }.filter { it.exists() }.map { entryOf(it) }
        return DirListing.Ok(dir, found, 0, "Android hides the root listing from apps; showing known top-level folders that exist.")
    }
    if (names == null) {
        val ext = Environment.getExternalStorageDirectory().path
        val p = dir.path
        val access = fileAccess(context)
        return when {
            !dir.exists() -> DirListing.Denied(dir, "This folder does not exist (or is hidden from apps).", null)
            Regex("/Android/(data|obb)(/|$)").containsMatchIn(p) ->
                DirListing.Denied(dir, "Android 11+ blocks other apps' Android/data and Android/obb folders, even with All files access. Only this app's own folder there is readable.", null)
            (p.startsWith(ext) || p.startsWith("/storage") || p.startsWith("/sdcard")) && access == FileAccess.LIMITED ->
                DirListing.Denied(dir, "Shared storage needs \"All files access\" to browse every folder.", DenyFix.GRANT_ALL_FILES)
            else -> DirListing.Denied(dir, "Protected by the system (Unix permissions / SELinux). Apps cannot list this folder.", null)
        }
    }
    val all = names.map { entryOf(it, countChildren = names.size <= 800) }
    val shown = if (showHidden) all else all.filter { !it.hidden }
    return DirListing.Ok(dir, shown, all.size - shown.size)
}

enum class FileSort(val label: String) { NAME("Name"), SIZE("Size"), DATE("Date"), TYPE("Type") }

fun List<FileEntry>.sorted(by: FileSort, descending: Boolean, foldersFirst: Boolean): List<FileEntry> {
    val base: Comparator<FileEntry> = when (by) {
        FileSort.NAME -> compareBy { it.name.lowercase() }
        FileSort.SIZE -> compareBy<FileEntry> { if (it.isDir) (it.childCount ?: 0).toLong() else it.size }.thenBy { it.name.lowercase() }
        FileSort.DATE -> compareBy<FileEntry> { it.modified }.thenBy { it.name.lowercase() }
        FileSort.TYPE -> compareBy<FileEntry> { it.kind.ordinal }.thenBy { it.file.extension.lowercase() }.thenBy { it.name.lowercase() }
    }
    val ordered = if (descending) base.reversed() else base
    return if (foldersFirst) sortedWith(compareBy<FileEntry> { !it.isDir }.then(ordered)) else sortedWith(ordered)
}

/** Recursive name search below [root]; calls [onHit] for each match, stops at [limit]. */
fun searchTree(root: File, matches: (String) -> Boolean, showHidden: Boolean, limit: Int, isActive: () -> Boolean, onHit: (FileEntry) -> Unit): Int {
    var n = 0
    root.walkTopDown()
        .onEnter { (showHidden || !it.name.startsWith(".") || it == root) && it.canRead() && isActive() }
        .forEach { f ->
            if (!isActive() || n >= limit) return n
            if (f != root && (showHidden || !f.name.startsWith(".")) && matches(f.name)) { onHit(entryOf(f, countChildren = false)); n++ }
        }
    return n
}

fun dirSize(f: File, isActive: () -> Boolean = { true }): Pair<Long, Int> {
    var bytes = 0L; var files = 0
    f.walkTopDown().onEnter { it.canRead() && isActive() && !isSymlink(it) }.forEach { if (it.isFile) { bytes += it.length(); files++ } }
    return bytes to files
}

// ---- Details ---------------------------------------------------------------------------------

/** Unix "ls -l" style mode string, e.g. drwxrwx--x. */
fun modeString(mode: Int): String {
    val type = when {
        OsConstants.S_ISDIR(mode) -> 'd'; OsConstants.S_ISLNK(mode) -> 'l'; OsConstants.S_ISCHR(mode) -> 'c'
        OsConstants.S_ISBLK(mode) -> 'b'; OsConstants.S_ISFIFO(mode) -> 'p'; OsConstants.S_ISSOCK(mode) -> 's'; else -> '-'
    }
    val bits = "rwxrwxrwx"
    return type + (0 until 9).joinToString("") { i -> if (mode and (1 shl (8 - i)) != 0) bits[i].toString() else "-" }
}

private val knownUids = mapOf(0 to "root", 1000 to "system", 1015 to "sdcard_rw", 1023 to "media_rw", 1028 to "sdcard_r", 2000 to "shell", 9997 to "everybody")

fun uidName(context: Context, uid: Int): String =
    knownUids[uid] ?: knownUids[uid % 100000] ?: context.packageManager.getNameForUid(uid) ?: uid.toString()

data class FileStat(val mode: String, val owner: String, val group: String, val inode: Long, val links: Long, val linkTarget: String?)

fun fileStat(context: Context, f: File): FileStat? = runCatching {
    val st = Os.lstat(f.path)
    val target = if (OsConstants.S_ISLNK(st.st_mode)) runCatching { Os.readlink(f.path) }.getOrNull() else null
    FileStat(modeString(st.st_mode), uidName(context, st.st_uid), uidName(context, st.st_gid), st.st_ino, st.st_nlink, target)
}.getOrNull()

sealed interface FilePreview {
    data class Text(val text: String, val truncated: Boolean) : FilePreview
    data class Hex(val dump: String) : FilePreview
    data class Image(val bitmap: Bitmap, val width: Int, val height: Int) : FilePreview
    data class None(val why: String) : FilePreview
}

fun preview(f: File, kind: FileKind): FilePreview = runCatching {
    if (!f.canRead()) return FilePreview.None("Not readable")
    if (kind == FileKind.IMAGE) {
        val b = decodeSampled(f, 1024) ?: return FilePreview.None("Could not decode image")
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { BitmapFactory.decodeFile(f.path, it) }
        return FilePreview.Image(b, o.outWidth, o.outHeight)
    }
    val max = 64 * 1024
    val bytes = f.inputStream().use { s -> val buf = ByteArray(max); val n = s.read(buf); if (n <= 0) ByteArray(0) else buf.copyOf(n) }
    if (bytes.isEmpty()) return FilePreview.Text("(empty file)", false)
    val binary = bytes.take(4096).any { it == 0.toByte() } || kind in setOf(FileKind.APK, FileKind.ARCHIVE, FileKind.VIDEO, FileKind.AUDIO, FileKind.PDF)
    if (!binary) FilePreview.Text(String(bytes, Charsets.UTF_8), f.length() > max)
    else FilePreview.Hex(hexDump(bytes.copyOf(minOf(bytes.size, 512))))
}.getOrElse { FilePreview.None(it.message ?: it.javaClass.simpleName) }

fun hexDump(b: ByteArray): String = buildString {
    for (off in b.indices step 16) {
        append("%06x  ".format(off))
        val row = b.copyOfRange(off, minOf(off + 16, b.size))
        row.forEach { append("%02x ".format(it)) }
        repeat(16 - row.size) { append("   ") }
        append(" ")
        row.forEach { val c = it.toInt() and 0xff; append(if (c in 32..126) c.toChar() else '.') }
        appendLine()
    }
}

fun decodeSampled(f: File, target: Int): Bitmap? {
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(f.path, o)
    if (o.outWidth <= 0) return null
    var s = 1; while (o.outWidth / (s * 2) >= target && o.outHeight / (s * 2) >= target) s *= 2
    return BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = s })
}

// ---- Actions ---------------------------------------------------------------------------------

fun fileUri(context: Context, f: File): Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", f)

fun openFileIntent(context: Context, f: File): Intent {
    val view = Intent(Intent.ACTION_VIEW).setDataAndType(fileUri(context, f), mimeOf(f.name) ?: "*/*")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return Intent.createChooser(view, "Open ${f.name} with").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

fun shareFilesIntent(context: Context, files: List<File>): Intent {
    val uris = ArrayList(files.filter { it.isFile }.map { fileUri(context, it) })
    val send = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0]).setType(mimeOf(files[0].name) ?: "*/*")
    else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris).setType("*/*")
    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

/** Picks "name (2).ext" style names so paste never overwrites. */
fun uniqueTarget(dir: File, name: String): File {
    var t = File(dir, name); if (!t.exists()) return t
    val base = name.substringBeforeLast('.', name); val ext = name.substringAfterLast('.', "").let { if (it.isEmpty() || it == name) "" else ".$it" }
    var i = 2
    while (t.exists()) { t = File(dir, "$base ($i)$ext"); i++ }
    return t
}

/** Copies or moves [sources] into [dest]. Returns (done, failed messages). */
fun pasteFiles(sources: List<File>, dest: File, move: Boolean): Pair<Int, List<String>> {
    var done = 0; val errors = mutableListOf<String>()
    sources.forEach { src ->
        try {
            if (src.isDirectory && (dest.canonicalPath + "/").startsWith(src.canonicalPath + "/")) throw IllegalArgumentException("can't paste a folder into itself")
            if (move && src.parentFile?.canonicalPath == dest.canonicalPath) { done++; return@forEach }
            val target = uniqueTarget(dest, src.name)
            if (move && src.renameTo(target)) { done++; return@forEach }
            if (!src.copyRecursively(target, overwrite = false)) throw IllegalStateException("copy failed")
            if (move && !src.deleteRecursively()) throw IllegalStateException("copied but could not delete source")
            done++
        } catch (e: Exception) { errors += "${src.name}: ${e.message}" }
    }
    return done to errors
}

fun deleteFiles(files: List<File>): Pair<Int, List<String>> {
    var done = 0; val errors = mutableListOf<String>()
    files.forEach { if (it.deleteRecursively()) done++ else errors += "${it.name}: not deleted (permission?)" }
    return done to errors
}

fun fileDate(ms: Long): String = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(ms))
