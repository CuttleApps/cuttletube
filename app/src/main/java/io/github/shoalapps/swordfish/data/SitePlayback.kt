package io.github.shoalapps.swordfish.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString

@Serializable
data class SiteCaptions(val language: String = "", val kind: String = "", val label: String = "")

/** What a video in Vimeo's own player is doing, as its page tells us. Times are in seconds. */
@Serializable
data class SitePlayback(
    /** The video is there and answers. Until then the page may be asking for something, such as a password. */
    val up: Boolean = false,
    val going: Boolean = false,
    val waiting: Boolean = false,
    val ended: Boolean = false,
    val at: Double = 0.0,
    val length: Double = 0.0,
    val buffered: Double = 0.0,
    val rate: Double = 1.0,
    val captions: List<SiteCaptions> = emptyList(),
    /** Which of [captions] is showing, or -1. */
    val caption: Int = -1,
    /** The owner's plan doesn't let the speed be changed. */
    val fixedSpeed: Boolean = false,
    val problem: String? = null,
) {
    companion object {
        /** The page couldn't get Vimeo's controls for other pages, which says nothing about the video. */
        const val NO_CONTROLS = "NoControls"

        /** [answer] is what the page returns: words with quotes around them that hold the real thing. */
        fun read(answer: String?): SitePlayback? = runCatching {
            json.decodeFromString<SitePlayback>(json.decodeFromString<String>(answer.orEmpty()))
        }.getOrNull()

        /** The page that holds [link]'s player, without its buttons if [ours] take their place. Its `s` says what the player is doing. */
        fun page(link: SiteLink, ours: Boolean): String {
            val player = (link.player + if (ours) "&controls=0&playsinline=1" else "").replace("&", "&amp;")
            return """
                <!DOCTYPE html><html><head><meta name="viewport" content="width=device-width, initial-scale=1">
                <style>html,body{margin:0;height:100%;background:#000;overflow:hidden}iframe{border:0;width:100%;height:100%;display:block}</style></head>
                <body><iframe src="$player" referrerpolicy="strict-origin-when-cross-origin" allow="autoplay; fullscreen; encrypted-media; picture-in-picture" allowfullscreen></iframe>
                <script src="https://player.vimeo.com/api/player.js"></script><script>
                var s={up:false,going:false,waiting:true,ended:false,at:0,length:0,buffered:0,rate:1,captions:[],caption:-1,fixedSpeed:false,problem:null},p=null;
                function no(){}
                function up(){
                  if(s.up)return;
                  p.getDuration().then(function(d){
                    if(s.up||!(d>0))return;
                    s.length=d;s.up=true;if($ours)p.play().catch(wrong);
                    p.setPlaybackRate(1).catch(function(){s.fixedSpeed=true});
                    p.getTextTracks().then(function(t){
                      s.captions=t.map(function(c){return{language:c.language||'',kind:c.kind||'',label:c.label||''}});
                      s.caption=t.findIndex(function(c){return c.mode==='showing'});
                    }).catch(no);
                  }).catch(no);
                }
                function wrong(e){
                  if(e&&e.name==='NotAllowedError'){s.going=false;s.waiting=false;return}
                  if(e&&(e.name==='PasswordError'||e.name==='AbortError'))return;
                  if(!e||!e.method||e.method==='play')s.problem=e&&e.name||'Error';
                }
                if(!window.Vimeo)s.problem='$NO_CONTROLS';else{
                  p=new Vimeo.Player(document.querySelector('iframe'));
                  p.ready().then(up).catch(wrong);
                  p.on('loaded',up);p.on('error',wrong);
                  p.on('play',function(){s.going=true;s.ended=false});
                  p.on('playing',function(){s.going=true;s.waiting=false});
                  p.on('pause',function(){s.going=false});
                  p.on('bufferstart',function(){s.waiting=true});
                  p.on('bufferend',function(){s.waiting=false});
                  p.on('timeupdate',function(d){if(d.seconds!==s.at)s.waiting=false;s.at=d.seconds;if(d.duration>0)s.length=d.duration});
                  p.on('seeked',function(d){s.at=d.seconds});
                  p.on('progress',function(d){s.buffered=d.seconds});
                  p.on('ended',function(){s.going=false;s.waiting=false;s.ended=true});
                  p.on('playbackratechange',function(d){s.rate=d.playbackRate});
                  setInterval(up,1500);
                }
                </script></body></html>
            """.trimIndent()
        }
    }
}

/** Whose buttons a video in Vimeo's player has. */
enum class SiteButtons {
    /** CuttleTube's, with Vimeo's hidden. */
    OURS,
    /** Vimeo's, because ours didn't get through to it. */
    THEIRS,
    /** Nobody's: it can't be played here. */
    NONE,
}

/** Notices when CuttleTube's buttons don't work, so that Vimeo's can come back. */
class SiteWatch(private val startMs: Long) {
    private var moved = false
    private var asked: Pair<Boolean, Long>? = null

    /** You pressed play or pause, and it should follow. */
    fun asked(play: Boolean, nowMs: Long) { asked = play to nowMs }

    fun judge(state: SitePlayback?, nowMs: Long): SiteButtons {
        if (state?.problem in GONE) return SiteButtons.NONE
        if (state?.problem != null) return SiteButtons.THEIRS
        if (state == null) return if (nowMs - startMs > SILENT_MS) SiteButtons.THEIRS else SiteButtons.OURS
        if (state.at > 0) moved = true
        val waited = asked
        if (waited != null) {
            if (state.going == waited.first) asked = null
            else if (nowMs - waited.second > IGNORED_MS) return SiteButtons.THEIRS
        }
        // A password or another question may be on screen before it's up, so that can take as long as it likes.
        if (!state.up) upSinceMs = 0 else if (upSinceMs == 0L) upSinceMs = nowMs
        return if (state.going && !moved && upSinceMs > 0 && nowMs - upSinceMs > STUCK_MS) SiteButtons.THEIRS else SiteButtons.OURS
    }

    private var upSinceMs = 0L

    private companion object {
        /** What Vimeo says about a video that nobody's buttons would start. */
        val GONE = setOf("PrivacyError", "NotFoundError")
        const val SILENT_MS = 15_000L
        const val IGNORED_MS = 8_000L
        const val STUCK_MS = 25_000L
    }
}
