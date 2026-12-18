package nl.lumio.tv

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache

/** Afbeeldingen (posters, achtergronden) blijven in het geheugen en op schijf bewaard, zodat bladeren soepel blijft. */
class LumioApplication : Application(), ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.28).build() }
            .diskCache { DiskCache.Builder().directory(cacheDir.resolve("img")).maxSizeBytes(300L * 1024 * 1024).build() }
            .respectCacheHeaders(false)
            .allowRgb565(true)
            .crossfade(false)
            .build()
}
