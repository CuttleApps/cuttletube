package io.github.shoalapps.swordfish.data

/**
 * The videos in a list matching a search: every word typed has to appear in the title
 * or the channel name, ignoring case. A blank search keeps everything, in order.
 */
fun searchVideos(videos: List<VideoItem>, query: String): List<VideoItem> {
    val words = query.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return videos
    return videos.filter { v ->
        words.all { v.title.contains(it, ignoreCase = true) || v.channelName.contains(it, ignoreCase = true) }
    }
}
