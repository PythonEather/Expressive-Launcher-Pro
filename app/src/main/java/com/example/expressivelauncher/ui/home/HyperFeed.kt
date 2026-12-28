package com.example.expressivelauncher.ui.home

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import android.util.Xml
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.expressivelauncher.R
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser

private data class Story(val title: String, val link: String, val image: String?)

private object FeedCache {
    var url = ""
    var at = 0L
    var stories: List<Story> = emptyList()
    val images = LruCache<String, ImageBitmap>(12)

    fun fresh(wanted: String) = url == wanted && stories.isNotEmpty() && System.currentTimeMillis() - at < 30 * 60_000L
}

private const val MAX_BYTES = 2_000_000

/** Downloads at most [MAX_BYTES]; anything bigger is refused rather than held in memory. */
private fun download(address: String): ByteArray {
    val link = URL(address)
    require(link.protocol == "https")
    val connection = link.openConnection() as HttpURLConnection
    connection.connectTimeout = 8000
    connection.readTimeout = 8000
    return try {
        connection.inputStream.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
                require(out.size() <= MAX_BYTES)
            }
            out.toByteArray()
        }
    } finally {
        connection.disconnect()
    }
}

/** RSS and Atom: the first stories with a title and a web link, and their pictures where the feed gives one. */
private fun parse(bytes: ByteArray): List<Story> {
    val parser = Xml.newPullParser()
    // Android turns namespaces on; with them off, "media:thumbnail" keeps its full name
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
    parser.setInput(bytes.inputStream(), null)
    val stories = mutableListOf<Story>()
    var inside = false
    var title = ""
    var link = ""
    var image: String? = null
    val picture = Regex("<img[^>]+src=[\"'](https://[^\"']+)")
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT && stories.size < 6) {
        val name = parser.name
        if (event == XmlPullParser.START_TAG) {
            if (name == "item" || name == "entry") {
                inside = true; title = ""; link = ""; image = null
            } else if (inside) when (name) {
                "title" -> title = parser.nextText().trim()
                "link" -> {
                    val href = parser.getAttributeValue(null, "href")
                    val rel = parser.getAttributeValue(null, "rel")
                    if (href == null) link = parser.nextText().trim()
                    else if (rel == null || rel == "alternate") link = href
                }
                "media:thumbnail", "media:content", "enclosure" -> {
                    val url = parser.getAttributeValue(null, "url")
                    val type = parser.getAttributeValue(null, "type")
                    if (image == null && url != null && (type == null || type.startsWith("image"))) image = url
                }
                "description", "content:encoded", "content" -> if (parser.getAttributeValue(null, "type") != "xhtml") {
                    val body = parser.nextText()
                    if (image == null) image = picture.find(body)?.groupValues?.get(1)
                }
            }
        } else if (event == XmlPullParser.END_TAG && (name == "item" || name == "entry")) {
            inside = false
            if (title.isNotEmpty() && (link.startsWith("https://") || link.startsWith("http://"))) stories.add(Story(title, link, image))
        }
        event = parser.next()
    }
    return stories
}

private fun picture(address: String): ImageBitmap? = runCatching {
    val bytes = download(address)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= 320) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.RGB_565 }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
}.getOrNull()

/** The picture feed of the -1 screen, read from one RSS or Atom address. */
@Composable
internal fun HyperFeed(url: String, onOpen: (String) -> Unit, onDiscover: (() -> Unit)?, modifier: Modifier = Modifier) {
    var attempt by remember { mutableIntStateOf(0) }
    // null while loading, empty when it failed
    val stories by produceState<List<Story>?>(if (FeedCache.fresh(url)) FeedCache.stories else null, url, attempt) {
        if (!FeedCache.fresh(url)) {
            value = null
            val loaded = withContext(Dispatchers.IO) { runCatching { parse(download(url)) }.getOrDefault(emptyList()) }
            if (loaded.isNotEmpty()) {
                FeedCache.url = url
                FeedCache.at = System.currentTimeMillis()
                FeedCache.stories = loaded
            }
            value = loaded
        } else value = FeedCache.stories
    }
    Column(modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.hyper_news), Modifier.weight(1f), color = VaultInk, fontWeight = FontWeight.Bold)
            if (onDiscover != null) Text(
                stringResource(R.string.hyper_discover) + " \u203A",
                Modifier.clickable(onClick = onDiscover).padding(4.dp), color = VaultInk.copy(alpha = 0.6f),
            )
        }
        val list = stories
        if (list == null) Text("\u2026", color = VaultInk.copy(alpha = 0.6f))
        else if (list.isEmpty()) Text(
            stringResource(R.string.hyper_news_error),
            Modifier.fillMaxWidth().clickable { attempt++ }.padding(vertical = 12.dp), color = VaultInk.copy(alpha = 0.7f),
        )
        else list.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { story -> StoryTile(story, { onOpen(story.link) }, Modifier.weight(1f)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StoryTile(story: Story, onClick: () -> Unit, modifier: Modifier) {
    val image by produceState(story.image?.let { FeedCache.images.get(it) }, story.image) {
        val address = story.image ?: return@produceState
        value = FeedCache.images.get(address)
            ?: withContext(Dispatchers.IO) { picture(address) }?.also { FeedCache.images.put(address, it) }
    }
    Column(modifier.clickable(onClick = onClick), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.12f))) {
            image?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        Text(story.title, color = VaultInk, style = MaterialTheme.typography.labelMedium, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
