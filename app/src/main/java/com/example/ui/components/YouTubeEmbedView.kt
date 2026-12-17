package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeEmbedView(
    videoId: String,
    isMuted: Boolean,
    qualityHint: String,
    onEmbedError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val htmlContent = remember(videoId, qualityHint) {
        buildYouTubeEmbedHtml(videoId = videoId, initialMuted = isMuted, qualityHint = qualityHint)
    }

    LaunchedEffect(isMuted, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        val js = if (isMuted) "if(window.setQuadMuted){window.setQuadMuted(true);}"
        else "if(window.setQuadMuted){window.setQuadMuted(false);}"
        wv.evaluateJavascript(js, null)
    }

    AndroidView(
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(AndroidColor.parseColor("#080B10"))
                // Clamp logical viewport scale to encourage YouTube ABR to stream 240p/360p low-bandwidth video
                setInitialScale(50)
                isFocusable = false
                isFocusableInTouchMode = false

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    loadWithOverviewMode = true
                    useWideViewPort = false
                    cacheMode = WebSettings.LOAD_DEFAULT
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                }

                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onPlayerError(code: Int) {
                            post {
                                onEmbedError("YouTube gömülü oynatma hatası ($code)")
                            }
                        }
                    },
                    "QuadBridge"
                )

                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        if (request?.isForMainFrame == true) {
                            onEmbedError("YouTube bağlantısı kurulamadı")
                        }
                    }
                }

                loadDataWithBaseURL(
                    "https://www.youtube.com",
                    htmlContent,
                    "text/html",
                    "UTF-8",
                    null
                )
                webViewRef = this
            }
        },
        update = { view ->
            val currentTag = view.tag as? String
            val nextTag = "$videoId|$qualityHint"
            if (currentTag != nextTag) {
                view.tag = nextTag
                view.loadDataWithBaseURL(
                    "https://www.youtube.com",
                    htmlContent,
                    "text/html",
                    "UTF-8",
                    null
                )
            }
        },
        modifier = modifier
    )

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                loadUrl("about:blank")
                destroy()
            }
            webViewRef = null
        }
    }
}

private fun buildYouTubeEmbedHtml(
    videoId: String,
    initialMuted: Boolean,
    qualityHint: String
): String {
    val muteFlag = if (initialMuted) 1 else 0
    return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
          <style>
            html, body { margin:0; padding:0; width:100%; height:100%; background:#080B10; overflow:hidden; }
            #player { position:absolute; top:0; left:0; width:100%; height:100%; }
          </style>
        </head>
        <body>
          <div id="player"></div>
          <script>
            var tag = document.createElement('script');
            tag.src = "https://www.youtube.com/iframe_api";
            var firstScriptTag = document.getElementsByTagName('script')[0];
            firstScriptTag.parentNode.insertBefore(tag, firstScriptTag);

            var ytPlayer = null;
            var desiredMuted = ${if (initialMuted) "true" else "false"};

            window.setQuadMuted = function(muted) {
              desiredMuted = muted;
              if (ytPlayer && typeof ytPlayer.mute === 'function') {
                if (muted) ytPlayer.mute(); else { ytPlayer.unMute(); ytPlayer.setVolume(100); }
              }
            };

            function onYouTubeIframeAPIReady() {
              ytPlayer = new YT.Player('player', {
                videoId: '$videoId',
                playerVars: {
                  autoplay: 1,
                  controls: 0,
                  disablekb: 1,
                  fs: 0,
                  modestbranding: 1,
                  playsinline: 1,
                  rel: 0,
                  mute: $muteFlag,
                  vq: '$qualityHint'
                },
                events: {
                  onReady: function(e) {
                    if (typeof e.target.setPlaybackQuality === 'function') {
                      e.target.setPlaybackQuality('$qualityHint');
                    }
                    if (desiredMuted) e.target.mute(); else { e.target.unMute(); e.target.setVolume(100); }
                    e.target.playVideo();
                  },
                  onStateChange: function(e) {
                    if (e.data === 1 && typeof e.target.setPlaybackQuality === 'function') {
                      e.target.setPlaybackQuality('$qualityHint');
                    }
                  },
                  onError: function(e) {
                    if (window.QuadBridge) {
                      window.QuadBridge.onPlayerError(e.data || -1);
                    }
                  }
                }
              });
            }
          </script>
        </body>
        </html>
    """.trimIndent()
}
