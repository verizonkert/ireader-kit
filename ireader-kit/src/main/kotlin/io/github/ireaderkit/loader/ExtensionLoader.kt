package io.github.ireaderkit.loader

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import dalvik.system.DexClassLoader
import dalvik.system.PathClassLoader
import io.github.ireaderkit.model.ExtensionEntry
import io.github.ireaderkit.model.LoadedExtension
import io.github.ireaderkit.repo.ExtensionRepoClient
import ireader.core.source.Dependencies
import ireader.core.source.Source
import java.io.File

/**
 * Loads IReader extension APKs (downloaded or installed) using Android class loaders and
 * instantiates their [Source] entrypoint with [Dependencies].
 */
class ExtensionLoader(
    private val context: Context,
    private val dependencies: Dependencies,
) {
    private val optimizedDexDir: File by lazy {
        File(context.codeCacheDir, "ireader_kit_dex").apply { mkdirs() }
    }

    /**
     * Loads an extension from a local `.apk` file via [DexClassLoader].
     */
    fun loadFromApk(
        apkFile: File,
        entry: ExtensionEntry? = null,
    ): LoadedExtension {
        require(apkFile.exists() && apkFile.isFile) {
            "Extension APK does not exist: ${apkFile.absolutePath}"
        }
        // Android 14+ requires dynamically loaded dex/apk files to be read-only.
        apkFile.setReadOnly()

        val pkgInfo = getArchivePackageInfo(apkFile)
        val packageName = pkgInfo?.packageName ?: entry?.pkg ?: apkFile.nameWithoutExtension
        val appInfo = pkgInfo?.applicationInfo
        val metaSourceClass = appInfo?.metaData?.getString(META_SOURCE_CLASS)

        val classLoader = DexClassLoader(
            apkFile.absolutePath,
            optimizedDexDir.absolutePath,
            null,
            context.classLoader,
        )

        val source = instantiateSource(
            classLoader = classLoader,
            packageName = packageName,
            explicitClassName = metaSourceClass,
        )

        return LoadedExtension(
            packageName = packageName,
            name = entry?.name ?: source.name,
            lang = entry?.lang ?: source.lang,
            id = entry?.id ?: source.id,
            versionName = pkgInfo?.versionName ?: entry?.version ?: "1.0",
            versionCode = pkgInfo?.longVersionCodeCompat() ?: entry?.code?.toLong() ?: 1L,
            source = source,
            entry = entry,
            sha256 = runCatching { ExtensionRepoClient.sha256Hex(apkFile) }.getOrNull(),
        )
    }

    /**
     * Scans installed packages on the device that declare an IReader extension entrypoint.
     */
    fun loadInstalled(): List<LoadedExtension> {
        val pm = context.packageManager
        val packages = getInstalledPackagesCompat(pm)
        return packages.mapNotNull { pkgInfo ->
            val appInfo = pkgInfo.applicationInfo ?: return@mapNotNull null
            val metaSourceClass = appInfo.metaData?.getString(META_SOURCE_CLASS)
            val isIReaderPkg = pkgInfo.packageName.startsWith("ireader.") || metaSourceClass != null
            if (!isIReaderPkg) return@mapNotNull null

            runCatching {
                val classLoader = PathClassLoader(appInfo.sourceDir, context.classLoader)
                val source = instantiateSource(
                    classLoader = classLoader,
                    packageName = pkgInfo.packageName,
                    explicitClassName = metaSourceClass,
                )
                LoadedExtension(
                    packageName = pkgInfo.packageName,
                    name = source.name,
                    lang = source.lang,
                    id = source.id,
                    versionName = pkgInfo.versionName ?: "1.0",
                    versionCode = pkgInfo.longVersionCodeCompat(),
                    source = source,
                    entry = null,
                )
            }.getOrNull()
        }
    }

    private fun instantiateSource(
        classLoader: ClassLoader,
        packageName: String,
        explicitClassName: String?,
    ): Source {
        val candidates = buildList {
            if (!explicitClassName.isNullOrBlank()) {
                val resolved = if (explicitClassName.startsWith(".")) {
                    packageName + explicitClassName
                } else {
                    explicitClassName
                }
                add(resolved)
            }
            add(DEFAULT_EXTENSION_CLASS)
        }

        var lastError: Throwable? = null
        for (className in candidates) {
            try {
                val clazz = Class.forName(className, true, classLoader)
                val instance = runCatching {
                    clazz.getConstructor(Dependencies::class.java).newInstance(dependencies)
                }.getOrElse {
                    clazz.getDeclaredConstructor().newInstance()
                }
                if (instance is Source) {
                    return instance
                }
            } catch (t: Throwable) {
                lastError = t
            }
        }

        throw IllegalStateException(
            "Unable to load IReader Source from $packageName (tried $candidates)",
            lastError,
        )
    }

    @Suppress("DEPRECATION")
    private fun getArchivePackageInfo(apkFile: File): PackageInfo? {
        val pm = context.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(
                apkFile.absolutePath,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_META_DATA.toLong()),
            )
        } else {
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_META_DATA)
        }
    }

    @Suppress("DEPRECATION")
    private fun getInstalledPackagesCompat(pm: PackageManager): List<PackageInfo> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledPackages(
                PackageManager.PackageInfoFlags.of(PackageManager.GET_META_DATA.toLong()),
            )
        } else {
            pm.getInstalledPackages(PackageManager.GET_META_DATA)
        }
    }

    @Suppress("DEPRECATION")
    private fun PackageInfo.longVersionCodeCompat(): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) longVersionCode else versionCode.toLong()

    companion object {
        const val META_SOURCE_CLASS = "source.class"
        const val DEFAULT_EXTENSION_CLASS = "tachiyomix.extension.Extension"
    }
}
