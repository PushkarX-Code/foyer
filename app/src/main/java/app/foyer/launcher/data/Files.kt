package app.foyer.launcher.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

/** A place files are kept: the TV's own storage or a USB drive. */
data class Volume(val name: String, val root: File, val removable: Boolean, val free: Long, val total: Long)

enum class Kind { FOLDER, VIDEO, IMAGE, AUDIO, APK, OTHER }

data class Entry(val file: File, val name: String, val kind: Kind, val size: Long, val modified: Long, val children: Int = 0)

/** Browsing the TV's storage and USB drives, and opening what's on them. */
object Files {

    private val video = setOf("mp4", "mkv", "avi", "mov", "m4v", "webm", "ts", "m2ts", "wmv", "flv", "3gp", "mpg", "mpeg")
    private val image = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif")
    private val audio = setOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "wma")

    fun kind(name: String, isDir: Boolean = false): Kind {
        if (isDir) return Kind.FOLDER
        return when (name.substringAfterLast('.', "").lowercase()) {
            in video -> Kind.VIDEO
            in image -> Kind.IMAGE
            in audio -> Kind.AUDIO
            "apk" -> Kind.APK
            else -> Kind.OTHER
        }
    }

    fun mime(name: String): String = when (val ext = name.substringAfterLast('.', "").lowercase()) {
        "mkv" -> "video/x-matroska"
        "apk" -> "application/vnd.android.package-archive"
        else -> android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: when (kind(name)) {
            Kind.VIDEO -> "video/*"; Kind.IMAGE -> "image/*"; Kind.AUDIO -> "audio/*"; else -> "*/*"
        }
    }

    /** Whether Froyer may read every folder (Android 11 and later call this "All files access"). */
    fun canReadAll(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    fun accessSettings(context: Context): Intent? {
        if (Build.VERSION.SDK_INT < 30) return null
        return Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
            .takeIf { it.resolveActivity(context.packageManager) != null }
    }

    fun volumes(context: Context): List<Volume> {
        val sm = context.getSystemService(StorageManager::class.java) ?: return emptyList()
        return sm.storageVolumes.mapNotNull { v ->
            val dir = directory(v) ?: return@mapNotNull null
            if (!dir.exists()) return@mapNotNull null
            val name = if (v.isPrimary) "This TV" else v.getDescription(context).ifBlank { "USB drive" }
            Volume(name, dir, v.isRemovable, dir.usableSpace, dir.totalSpace)
        }
    }

    private fun directory(v: StorageVolume): File? =
        if (Build.VERSION.SDK_INT >= 30) v.directory
        else runCatching { File(v.javaClass.getMethod("getPath").invoke(v) as String) }.getOrNull()

    /** Folders first, then files, A to Z; hidden files left out. */
    fun list(dir: File): List<Entry> = (dir.listFiles() ?: emptyArray())
        .filter { !it.name.startsWith(".") }
        .map { f ->
            if (f.isDirectory) Entry(f, f.name, Kind.FOLDER, 0, f.lastModified(), f.list()?.count { !it.startsWith(".") } ?: 0)
            else Entry(f, f.name, kind(f.name), f.length(), f.lastModified())
        }
        .sortedWith(compareBy<Entry> { it.kind != Kind.FOLDER }.thenBy { it.name.lowercase() })

    fun uri(context: Context, file: File): Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)

    /** Opens a file in an app that can show it. False when no app on the TV can. */
    fun open(context: Context, file: File): Boolean {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri(context, file), mime(file.name))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) == null) return false
        return Apps.start(context, intent)
    }

    fun size(bytes: Long): String = when {
        bytes >= 1L shl 30 -> "%.1f GB".format(bytes / (1L shl 30).toDouble())
        bytes >= 10L shl 20 -> "${bytes shr 20} MB"
        bytes >= 1L shl 20 -> "%.1f MB".format(bytes / (1L shl 20).toDouble())
        bytes >= 1L shl 10 -> "${bytes shr 10} KB"
        else -> "$bytes B"
    }
}
