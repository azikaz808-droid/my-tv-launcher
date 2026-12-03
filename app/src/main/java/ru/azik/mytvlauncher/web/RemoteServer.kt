package ru.azik.mytvlauncher.web

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.concurrent.TimeUnit

/**
 * Минимальный HTTP-сервер пульта без внешних зависимостей.
 * Управляет ТВ через `input keyevent` (нужен root для приложений; иначе отдаёт ошибку),
 * а Home/громкость умеет и без root.
 */
class RemoteServer(
    private val context: Context,
    private val port: Int = DEFAULT_PORT,
    private val onKey: (Int) -> Boolean = { keyEvent(it) },
) {
    @Volatile
    private var running = false
    private var serverSocket: ServerSocket? = null
    private var thread: Thread? = null

    private val handler = Handler(Looper.getMainLooper())

    fun start(): Boolean {
        if (running) return true
        return try {
            val socket = ServerSocket(port)
            socket.reuseAddress = true
            serverSocket = socket
            running = true
            thread = Thread({
                while (running) {
                    try {
                        val client = socket.accept()
                        Thread { handle(client) }.start()
                    } catch (e: IOException) {
                        if (running) Thread.sleep(50)
                    }
                }
            }, "web-remote").apply { isDaemon = true; start() }
            true
        } catch (e: Exception) {
            false
        }
    }

    fun stop() {
        running = false
        try {
            serverSocket?.close()
        } catch (_: IOException) {
        }
        serverSocket = null
    }

    val isRunning: Boolean get() = running

    private fun handle(client: Socket) {
        try {
            val input = BufferedReader(InputStreamReader(client.getInputStream()))
            val requestLine = input.readLine() ?: return
            var line: String? = input.readLine()
            while (!line.isNullOrEmpty()) line = input.readLine()

            val parts = requestLine.split(" ")
            val path = if (parts.size >= 2) parts[1] else "/"
            val (status, body, contentType) = route(path)

            val bytes = body.toByteArray(Charsets.UTF_8)
            val header = buildString {
                append("HTTP/1.1 $status\r\n")
                append("Content-Type: $contentType; charset=utf-8\r\n")
                append("Content-Length: ${bytes.size}\r\n")
                append("Cache-Control: no-store\r\n")
                append("Connection: close\r\n\r\n")
            }
            val output: OutputStream = client.getOutputStream()
            output.write(header.toByteArray(Charsets.UTF_8))
            output.write(bytes)
            output.flush()
        } catch (e: Exception) {
            // клиент отвалился — не страшно
        } finally {
            try {
                client.close()
            } catch (_: IOException) {
            }
        }
    }

    private fun route(path: String): Triple<String, String, String> {
        val uri = path.trimEnd('/')
        return when {
            uri.isEmpty() || uri == "/" -> Triple("200 OK", PAGE, "text/html")
            uri.startsWith("/key") -> {
                val code = queryParam(path, "c")?.toIntOrNull()
                if (code == null) errorJson("bad code")
                else if (onKey(code)) okJson() else errorJson("key injection denied (no root)")
            }
            uri.startsWith("/home") -> {
                handler.post {
                    val intent = Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_HOME)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                }
                okJson()
            }
            uri.startsWith("/back") ->
                if (onKey(4)) okJson() else errorJson("key injection denied (no root)")
            uri.startsWith("/vol") -> {
                val delta = queryParam(path, "d")?.toIntOrNull() ?: 0
                adjustVolume(delta)
                okJson()
            }
            else -> Triple("404 Not Found", "{\"ok\":false}", "application/json")
        }
    }

    private fun adjustVolume(delta: Int) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            if (delta >= 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
            AudioManager.FLAG_SHOW_UI,
        )
    }

    private fun queryParam(path: String, name: String): String? {
        val index = path.indexOf('?')
        if (index < 0) return null
        val query = path.substring(index + 1)
        for (pair in query.split('&')) {
            val kv = pair.split('=', limit = 2)
            if (kv.size == 2 && kv[0] == name) {
                return try {
                    URLDecoder.decode(kv[1], "UTF-8")
                } catch (e: Exception) {
                    kv[1]
                }
            }
        }
        return null
    }

    private fun okJson() = Triple("200 OK", "{\"ok\":true}", "application/json")
    private fun errorJson(message: String) =
        Triple("200 OK", "{\"ok\":false,\"error\":\"$message\"}", "application/json")

    companion object {
        const val DEFAULT_PORT = 8080

        /** `input keyevent` работает только из shell/root — пробуем su, затем прямой вызов. */
        fun keyEvent(code: Int): Boolean {
            val commands = listOf(
                arrayOf("su", "-c", "input keyevent $code"),
                arrayOf("input", "keyevent", code.toString()),
            )
            for (command in commands) {
                try {
                    val process = ProcessBuilder(*command)
                        .redirectErrorStream(true)
                        .start()
                    val finished = process.waitFor(3, TimeUnit.SECONDS)
                    if (finished && process.exitValue() == 0) return true
                    process.destroyForcibly()
                } catch (_: Exception) {
                }
            }
            return false
        }

        fun localIp(): String {
            try {
                for (networkInterface in NetworkInterface.getNetworkInterfaces()) {
                    if (!networkInterface.isUp || networkInterface.isLoopback) continue
                    val name = networkInterface.name
                    if (name.startsWith("tun") || name.startsWith("docker")) continue
                    for (address in networkInterface.inetAddresses) {
                        if (address is Inet4Address && address.isSiteLocalAddress) {
                            return address.hostAddress ?: ""
                        }
                    }
                }
            } catch (_: Exception) {
            }
            return ""
        }

        private const val PAGE = """
<!doctype html><html lang="ru"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,user-scalable=no">
<title>Мой ТВ бокс · Пульт</title>
<style>
:root{color-scheme:dark}
*{box-sizing:border-box;-webkit-tap-highlight-color:transparent}
body{margin:0;min-height:100vh;font-family:-apple-system,SF Pro Display,Segoe UI,Roboto,sans-serif;
background:radial-gradient(1200px 700px at 20% -10%,#1d3a5f 0%,#0a1018 55%,#05080d 100%);color:#f2f6ff;
display:flex;align-items:center;justify-content:center;padding:24px}
.app{width:100%;max-width:520px}
h1{font-size:17px;font-weight:600;letter-spacing:.2px;margin:0 0 4px;opacity:.95}
.sub{font-size:12px;opacity:.55;margin-bottom:20px}
.pad{display:grid;grid-template-columns:repeat(3,1fr);gap:12px;margin-bottom:14px}
button{border:0;cursor:pointer;font:inherit;color:#eaf1ff;
background:linear-gradient(180deg,rgba(255,255,255,.16),rgba(255,255,255,.06));
border:1px solid rgba(255,255,255,.16);backdrop-filter:blur(18px);-webkit-backdrop-filter:blur(18px);
border-radius:20px;height:76px;font-size:22px;font-weight:600;box-shadow:0 10px 30px rgba(0,0,0,.35);
transition:transform .08s ease,background .15s ease}
button:active{transform:scale(.95);background:rgba(255,255,255,.22)}
.wide{width:100%;height:64px;font-size:17px;margin-top:10px}
.row{display:grid;grid-template-columns:1fr 1fr;gap:12px;margin-top:10px}
.sp{visibility:hidden}
.ok{height:76px;font-size:19px}
.hint{margin-top:18px;font-size:12px;line-height:1.5;opacity:.5;text-align:center}
#status{position:fixed;left:50%;transform:translateX(-50%);bottom:18px;padding:10px 18px;border-radius:16px;
background:rgba(20,30,45,.85);border:1px solid rgba(255,255,255,.12);font-size:13px;opacity:0;transition:opacity .2s}
</style></head><body><div class="app">
<h1>Мой ТВ бокс</h1><div class="sub">Пульт в браузере телефона</div>
<div class="pad">
<div></div><button onclick="k(19)">▲</button><div></div>
<button onclick="k(21)">◀</button><button class="ok" onclick="k(23)">OK</button><button onclick="k(22)">▶</button>
<div></div><button onclick="k(20)">▼</button><div></div>
</div>
<button class="wide" onclick="h('/back')">◀ Назад</button>
<button class="wide" onclick="h('/home')">⌂ Домой</button>
<button class="wide" onclick="h('/vol?d=-1')">🔉 Тише</button>
<button class="wide" onclick="h('/vol?d=1')">🔊 Громче</button>
<div class="row">
<button onclick="k(85)">⏯ Пауза</button>
<button onclick="k(3)">⌂ Home</button>
</div>
<div class="hint">Стрелки и OK работают, когда активен лаунчер.<br>В iOS/Android-приложениях — нужен root (на этой приставке его нет для приложений).<br>Громкость и «Домой» работают всегда.</div>
<div id="status"></div></div>
<script>
function show(t){const s=document.getElementById('status');s.textContent=t;s.style.opacity=1;
clearTimeout(window._t);window._t=setTimeout(()=>s.style.opacity=0,1400);}
async function k(c){const r=await fetch('/key?c='+c).then(x=>x.json()).catch(()=>({ok:false}));
show(r.ok?'OK':'Нет доступа к кнопкам');}
async function h(u){const r=await fetch(u).then(x=>x.json()).catch(()=>({ok:false}));
show(r.ok?'OK':'Ошибка');}
</script></body></html>
"""
    }
}
