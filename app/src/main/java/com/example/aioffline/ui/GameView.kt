package com.example.aioffline.ui

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import kotlin.coroutines.resume

/**
 * A05.30: the AI's game runs in a sandboxed WebView: JavaScript on, but no network, no files,
 * no navigation and no bridge to the app. Uncaught errors are collected for the AI to fix.
 */
internal object GameSandbox {
    private const val BASE = "https://game.axt.invalid/"
    const val LOAD_FAILED = "Không tải được trang game"

    /**
     * A05.37: the page itself arrives as a data: URL on some WebView versions (phone 23:37: blocking it showed
     * "net::ERR_HTTP_RESPONSE_CODE_FAILURE"). Local schemes load normally; everything else stays blocked.
     */
    fun allowed(url: String): Boolean = url.substringBefore(':').lowercase() in setOf("data", "blob", "about")

    @SuppressLint("SetJavaScriptEnabled")
    fun configure(web: WebView, onError: (String) -> Unit) {
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true          // high scores in localStorage
            blockNetworkLoads = true
            allowFileAccess = false
            allowContentAccess = false
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
            mediaPlaybackRequiresUserGesture = true
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
            // Anything the page asks for besides itself gets an empty answer (no network, no files).
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                if (allowed(request.url.toString())) null
                else WebResourceResponse("text/plain", "utf-8", 403, "Blocked", emptyMap(), ByteArrayInputStream(ByteArray(0)))
            // The game page itself failed to load: report it so the check and the player do not say "no errors".
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: android.webkit.WebResourceError) {
                if (request.isForMainFrame) onError("$LOAD_FAILED (${error.description})")
            }
            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                if (request.isForMainFrame) onError("$LOAD_FAILED (mã ${response.statusCode})")
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(m: ConsoleMessage): Boolean {
                if (m.messageLevel() == ConsoleMessage.MessageLevel.ERROR)
                    onError("dòng ${m.lineNumber()}: ${m.message().take(200)}")
                return true
            }
        }
    }

    fun load(web: WebView, html: String) = web.loadDataWithBaseURL(BASE, html, "text/html", "utf-8", null)

    /**
     * A05.49 (phone 23:14: white screen, "Chơi lại" cut off at the top edge): a game sizes itself from innerWidth and
     * innerHeight when it starts. Loaded before the view had its size, it saw 0×0: an empty canvas, game over at once,
     * everything centred on the top edge, a background 0 px tall. Load once the view has been laid out, as [check] does.
     */
    fun loadWhenSized(web: WebView, html: String) = whenSized(web) { load(web, html) }

    /** Runs [action] once, as soon as [view] is laid out with a width and a height (at once if it already is). */
    fun whenSized(view: View, action: () -> Unit) {
        if (view.width > 0 && view.height > 0) { action(); return }
        view.addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
            override fun onLayoutChange(v: View, left: Int, top: Int, right: Int, bottom: Int,
                                        oldLeft: Int, oldTop: Int, oldRight: Int, oldBottom: Int) {
                if (right <= left || bottom <= top) return
                v.removeOnLayoutChangeListener(this)
                action()
            }
        })
    }

    /** A05.39: runs before the game's scripts (check only) to note which elements listen for taps or keys. */
    private const val RECORD = "<script>(function(){var L=window.__axt=[];var a=EventTarget.prototype.addEventListener;" +
        "EventTarget.prototype.addEventListener=function(t,f,o){try{L.push([this,String(t)])}catch(e){}return a.call(this,t,f,o)}})();</script>"

    fun recorded(html: String): String {
        val at = com.example.aioffline.GameStudio.headAt(html)
        return html.substring(0, at) + RECORD + html.substring(at)
    }

    /**
     * Measures the page as a person sees it: "w=…;h=…;b=VH,…;bg=…;cw=…;d=…" (per button V visible on screen, H reacts to a tap;
     * bg page background set; cw canvas width in % of the screen; d visible buttons still in the browser's default look).
     */
    private const val MEASURE = "(function(){var L=window.__axt||[];var tap=/^(click|touchstart|touchend|pointerdown|pointerup|mousedown|mouseup)${'$'}/;" +
        "function has(e){for(var i=0;i<L.length;i++)if(L[i][0]===e&&tap.test(L[i][1]))return true;return false}" +
        "function handled(e){for(var n=e;n;n=n.parentNode)if(has(n)||n.onclick||n.ontouchstart||n.onpointerdown||n.onmousedown)return true;return has(window)}" +
        "function plain(s){return s.backgroundImage=='none'&&(s.backgroundColor=='rgba(0, 0, 0, 0)'||s.backgroundColor=='transparent')}" +
        "var bg=document.body&&plain(getComputedStyle(document.body))&&plain(getComputedStyle(document.documentElement))?0:1;" +
        "var cv=document.querySelector('canvas'),cw=cv?Math.round(cv.getBoundingClientRect().width*100/innerWidth):0;" +
        "var ref=document.createElement('button');ref.style.all='revert';(document.body||document.documentElement).appendChild(ref);" +
        "var rs=getComputedStyle(ref),rb=rs.backgroundColor,rr=rs.borderTopLeftRadius;ref.remove();" +
        "var b=document.querySelectorAll('button,[onclick],[role=button]'),o=[],d=0;" +
        "for(var i=0;i<b.length&&i<20;i++){var r=b[i].getBoundingClientRect(),s=getComputedStyle(b[i]);" +
        "var v=r.width>=16&&r.height>=16&&r.bottom>0&&r.top<innerHeight&&r.right>0&&r.left<innerWidth&&s.display!='none'&&s.visibility!='hidden'&&parseFloat(s.opacity)>0.1;" +
        "if(v&&b[i].tagName=='BUTTON'&&s.backgroundColor==rb&&s.borderTopLeftRadius==rr)d++;" +
        "o.push((v?'1':'0')+(handled(b[i])?'1':'0'))}" +
        "return 'w='+innerWidth+';h='+innerHeight+';b='+o.join(',')+';bg='+bg+';cw='+cw+';d='+d+';o='+(window.__axtLost||0)})()"

    /** A05.51: the page shows a lost game (its text only: a "Game over" drawn on the canvas is not seen). */
    private const val LOST = "(function(){var t=document.body?document.body.innerText||'':'';return /game\\s*over|thua|kết thúc|chơi lại/i.test(t)})()"

    /**
     * A05.51 (host run, the real Gemma's snake: it stood still at the start and "bit its tail" 0.2 s after "Bắt Đầu", which
     * the check never pressed, so the game passed): notes whether a lost game shows already, presses a visible start button
     * (not an arrow), and taps the canvas as before. Inside a function: the old "var c=…" ran in the page's global scope, so
     * a game with its own top-level "const c" got a made-up error ("Identifier 'c' has already been declared") to fix.
     */
    private const val START = "(function(){try{window.__axtO0=" + LOST + ";" +
        "var bs=document.querySelectorAll('button,[role=button]');for(var i=0;i<bs.length&&i<20;i++){" +
        "var r=bs[i].getBoundingClientRect(),s=getComputedStyle(bs[i]),t=(bs[i].innerText||'').trim();" +
        "if(r.width>0&&r.height>0&&s.display!='none'&&s.visibility!='hidden'&&/bắt đầu|^chơi(?! lại)|start|play/i.test(t)&&!/[◀▲▼▶←↑↓→]/.test(t)){bs[i].click();break}}" +
        "var c=document.querySelector('canvas')||document.body;c.dispatchEvent(new MouseEvent('click',{bubbles:true,clientX:200,clientY:300}));" +
        "}catch(e){console.error(String(e))}})()"

    /** 0.6 s after the start, before any key or button: lost by now, untouched, is a broken game ([MEASURE] o=1). Then a key. */
    private const val STEER = "(function(){try{window.__axtLost=(!window.__axtO0&&" + LOST + ")?1:0;" +
        "document.dispatchEvent(new KeyboardEvent('keydown',{key:'ArrowRight',code:'ArrowRight',keyCode:39,bubbles:true}));" +
        "}catch(e){console.error(String(e))}})()"

    /** Runs the game off screen for a moment, starts it, presses a key and taps, and returns the JavaScript errors seen. */
    suspend fun check(context: Context, html: String, waitMs: Long = 2500): List<String> = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { cont ->
            val errors = mutableListOf<String>()
            val web = WebView(context)
            val handler = Handler(Looper.getMainLooper())
            var done = false
            fun finish() {
                if (done) return
                done = true
                web.stopLoading(); web.destroy()
                if (cont.isActive) cont.resume(errors.distinct().take(5))
            }
            configure(web) { errors += it }
            // The size of the real "Chơi thử" screen (below its top bar), so "the buttons are off screen" means the same there.
            val dm = context.resources.displayMetrics
            web.layout(0, 0, dm.widthPixels.coerceAtLeast(720), (dm.heightPixels - (64 * dm.density).toInt()).coerceAtLeast(1280))
            load(web, recorded(html))
            handler.postDelayed({ if (!done) web.evaluateJavascript(START, null) }, waitMs / 2)
            handler.postDelayed({ if (!done) web.evaluateJavascript(STEER, null) }, waitMs / 2 + 600)
            handler.postDelayed({
                if (!done) web.evaluateJavascript(MEASURE) { probe ->
                    errors += com.example.aioffline.GameStudio.pageProblems(probe ?: "", html)
                    finish()
                }
            }, waitMs)
            handler.postDelayed({ finish() }, waitMs + 1500)   // no answer from the page: report what was seen
            cont.invokeOnCancellation { handler.post { finish() } }
        }
    }
}

/** Full screen "Chơi thử": the game, its errors (if any) and a button to let the AI fix them. */
@Composable
internal fun GameScreen(name: String, html: String, onFix: (List<String>) -> Unit, onDismiss: () -> Unit) {
    val c = LocalChatColors.current
    val errors = remember(html) { mutableStateListOf<String>() }
    var reload by remember { mutableIntStateOf(0) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(c.background)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.weight(1f), maxLines = 1)
                PillButton("Chơi lại") { errors.clear(); reload++ }
                Spacer(Modifier.width(8.dp))
                PillButton("Đóng", onClick = onDismiss)
            }
            // A05.49: the errors lie over the top of the game instead of pushing it down: a game that measured the screen
            // when it started keeps the size it measured (its buttons at the bottom stay on screen).
            Box(Modifier.fillMaxSize()) {
                key(reload) {
                    AndroidView(
                        factory = { ctx -> WebView(ctx).also { web -> GameSandbox.configure(web) { e -> if (e !in errors) errors += e }; GameSandbox.loadWhenSized(web, html) } },
                        onRelease = { it.destroy() },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (errors.isNotEmpty()) Row(
                    Modifier.fillMaxWidth().background(c.background.copy(alpha = 0.94f)).padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Lỗi khi chạy: " + errors.first(), style = MaterialTheme.typography.bodySmall,
                        color = com.example.aioffline.StatusLight.RED.color(), maxLines = 3, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    PillButton("AI sửa lỗi này", primary = true) { onFix(errors.distinct().take(4)) }
                }
            }
        }
    }
}
