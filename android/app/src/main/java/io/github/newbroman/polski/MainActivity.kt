package io.github.newbroman.polski

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.webkit.WebViewAssetLoader
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val assetLoader by lazy {
        WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.parseColor("#0f0f14")
        window.navigationBarColor = Color.parseColor("#0f0f14")

        // Native TTS engine — Android WebView does not implement speechSynthesis,
        // so the page's speech is routed here through the AndroidTTS bridge.
        tts = TextToSpeech(this) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) { fireTtsEvent(id, "start") }
                override fun onDone(id: String?) { fireTtsEvent(id, "end") }
                @Deprecated("deprecated base")
                override fun onError(id: String?) { fireTtsEvent(id, "error") }
                override fun onError(id: String?, errorCode: Int) { fireTtsEvent(id, "error") }
            })
        }

        webView = WebView(this).apply {
            setBackgroundColor(Color.parseColor("#0f0f14"))
            layoutParams = android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        setContentView(webView)

        with(webView.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
        }

        webView.addJavascriptInterface(TtsBridge(), "AndroidTTS")

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? = assetLoader.shouldInterceptRequest(request.url)

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                val url = request.url
                if (url.host == "appassets.androidplatform.net") return false
                return try {
                    startActivity(Intent(Intent.ACTION_VIEW, url)); true
                } catch (e: Exception) { false }
            }

            override fun onPageFinished(view: WebView, url: String?) {
                view.evaluateJavascript(SPEECH_SHIM, null)
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack() else finish()
            }
        })

        if (savedInstanceState == null) {
            webView.loadUrl("https://appassets.androidplatform.net/assets/polski.html")
        }
    }

    private fun fireTtsEvent(id: String?, type: String) {
        if (id == null) return
        webView.post {
            webView.evaluateJavascript("window.__ttsEvent && window.__ttsEvent('$id','$type')", null)
        }
    }

    private fun localeFor(lang: String): Locale = when {
        lang.startsWith("en") -> Locale.UK
        else -> Locale("pl", "PL")
    }

    inner class TtsBridge {
        @JavascriptInterface
        fun speak(id: String, text: String, lang: String, rate: Float, pitch: Float) {
            val engine = tts
            if (engine == null || !ttsReady) { fireTtsEvent(id, "error"); return }
            val langResult = engine.setLanguage(localeFor(lang))
            if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                fireTtsEvent(id, "error"); return
            }
            engine.setSpeechRate(if (rate > 0f) rate else 1f)
            engine.setPitch(if (pitch > 0f) pitch else 1f)
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
        }

        @JavascriptInterface
        fun stop() { tts?.stop() }
    }

    override fun onDestroy() {
        tts?.stop(); tts?.shutdown(); tts = null
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState); webView.saveState(outState)
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState); webView.restoreState(savedInstanceState)
    }

    companion object {
        // Replaces the (non-functional in WebView) Web Speech API with a shim that
        // calls the native AndroidTTS bridge and re-emits onstart/onend/onerror.
        private const val SPEECH_SHIM = """
(function(){
  if(window.__ttsShim) return; window.__ttsShim=true;
  var cbs={}, seq=0;
  window.__ttsEvent=function(id,type){
    var u=cbs[id]; if(!u) return;
    try{
      if(type==='start'){ if(u.onstart) u.onstart({}); return; }
      delete cbs[id];
      if(type==='error'){ if(u.onerror) u.onerror({error:'synthesis-failed'}); }
      else { if(u.onend) u.onend({}); }
    }catch(e){}
  };
  function Utter(text){ this.text=text||''; this.lang='pl-PL'; this.rate=1; this.pitch=1;
    this.volume=1; this.voice=null; this.onstart=null; this.onend=null; this.onerror=null; }
  var synth={
    speak:function(u){
      var id='u'+(seq++); cbs[id]=u;
      if(u && u.volume===0){ setTimeout(function(){window.__ttsEvent(id,'end');},10); return; }
      try{
        AndroidTTS.speak(id, String((u&&u.text)||''), String((u&&u.lang)||'pl-PL'),
          Number((u&&u.rate)||1), Number((u&&u.pitch)||1));
      }catch(e){ setTimeout(function(){window.__ttsEvent(id,'error');},10); }
    },
    cancel:function(){ try{AndroidTTS.stop();}catch(e){} },
    pause:function(){}, resume:function(){},
    getVoices:function(){ return [
      {lang:'pl-PL',name:'Polski (Android)',localService:true,default:true},
      {lang:'en-GB',name:'English (Android)',localService:true}
    ]; },
    get speaking(){return false;}, get pending(){return false;}, get paused(){return false;}
  };
  try{ Object.defineProperty(window,'SpeechSynthesisUtterance',{value:Utter,writable:true,configurable:true}); }
  catch(e){ window.SpeechSynthesisUtterance=Utter; }
  try{ Object.defineProperty(window,'speechSynthesis',{value:synth,configurable:true}); }
  catch(e){ try{ window.speechSynthesis=synth; }catch(_){} }
})();
"""
    }
}
