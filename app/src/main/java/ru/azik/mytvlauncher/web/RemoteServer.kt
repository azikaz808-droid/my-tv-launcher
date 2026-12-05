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
 * HTTP-пульт без внешних зависимостей.
 *
 * D-pad (`input keyevent`) без root работает только в окне самого лаунчера.
 * Для остальных приложений страница предлагает «курсор»: служба доступности
 * (RemoteInputService) двигает круг по экрану и делает тапы/свайпы.
 * Голос: телефон распознаёт речь в браузере и присылает текст сюда.
 */
class RemoteServer(
    private val context: Context,
    private val port: Int = DEFAULT_PORT,
    private val onKey: (Int) -> Boolean = { keyEvent(it) },
    private val onTap: ((Float, Float) -> Boolean)? = null,
    private val onTapCenter: (() -> Boolean)? = null,
    private val onCursor: ((Int, Int) -> Unit)? = null,
    private val onSwipe: ((Int, Int) -> Boolean)? = null,
    private val onVoice: ((String, String?) -> String?)? = null,
    private val onBack: (() -> Boolean)? = null,
    private val onDiag: (() -> String)? = null,
) {
    @Volatile
    private var running = false
    private var serverSocket: ServerSocket? = null
    private var thread: Thread? = null

    private val handler = Handler(Looper.getMainLooper())

    fun start(): Boolean {
        if (running && serverSocket?.isClosed == false) return true
        stop()
        return try {
            val socket = ServerSocket()
            socket.reuseAddress = true
            socket.bind(java.net.InetSocketAddress(port), 50)
            serverSocket = socket
            running = true
            thread = Thread({
                while (running) {
                    try {
                        val client = socket.accept()
                        Thread { handle(client) }.start()
                    } catch (t: Throwable) {
                        if (!running) break
                        try {
                            Thread.sleep(80)
                        } catch (_: InterruptedException) {
                            // сервер останавливают — выходим на следующей проверке running
                        }
                    }
                }
            }, "web-remote").apply { isDaemon = true; start() }
            true
        } catch (e: Exception) {
            running = false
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
        thread = null
    }

    val isRunning: Boolean get() = running

    /** Живой ли реально поток accept; Android иногда «теряет» порт после сна/смены сети. */
    val isAlive: Boolean
        get() = running && serverSocket?.isClosed == false && thread?.isAlive == true

    /** Перезапускает сервер, если поток умер, не трогая рабочий экземпляр. */
    fun ensureRunning() {
        if (!isAlive) {
            stop()
            start()
        }
    }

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

            uri.startsWith("/status") -> Triple(
                "200 OK",
                "{\"ok\":true,\"cursor\":${onTapCenter != null},\"keyMode\":\"launcher\"}",
                "application/json",
            )

            uri.startsWith("/key") -> {
                val code = queryParam(path, "c")?.toIntOrNull()
                if (code == null) errorJson("bad code")
                else if (onKey(code)) okJson() else errorJson("клавиши работают только в лаунчере")
            }

            uri.startsWith("/cursor") -> {
                val dx = queryParam(path, "dx")?.toIntOrNull() ?: 0
                val dy = queryParam(path, "dy")?.toIntOrNull() ?: 0
                val handlerFn = onCursor
                if (handlerFn == null) {
                    errorJson("курсор не включён: " + (onDiag?.invoke() ?: ""))
                } else {
                    handlerFn(dx, dy)
                    okJson()
                }
            }

            uri.startsWith("/swipe") -> {
                val dx = queryParam(path, "dx")?.toIntOrNull() ?: 0
                val dy = queryParam(path, "dy")?.toIntOrNull() ?: 0
                val handlerFn = onSwipe
                if (handlerFn != null && handlerFn(dx, dy)) okJson() else errorJson("курсор не включён: " + (onDiag?.invoke() ?: ""))
            }

            uri.startsWith("/diag") -> {
                val text = onDiag?.invoke() ?: "{\"ready\":false}"
                Triple("200 OK", text, "application/json")
            }

            uri.startsWith("/tap") -> {
                val x = queryParam(path, "x")?.toFloatOrNull()
                val y = queryParam(path, "y")?.toFloatOrNull()
                val done = if (x != null && y != null) {
                    onTap?.invoke(x, y) == true
                } else {
                    onTapCenter?.invoke() == true
                }
                if (done) okJson() else errorJson("курсор не включён: " + (onDiag?.invoke() ?: ""))
            }

            uri.startsWith("/voice") -> {
                val query = queryParam(path, "q").orEmpty()
                val target = queryParam(path, "t")
                if (query.isBlank()) {
                    errorJson("пустой запрос")
                } else {
                    val error = onVoice?.invoke(query, target)
                    if (error == null) okJson() else errorJson(error)
                }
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

            uri.startsWith("/back") -> {
                val handled = onBack?.invoke() == true
                if (handled || onKey(4)) okJson() else errorJson("нет доступа к Back")
            }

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

        /**
         * На прошивке X96 `su` из toolbox не понимает `-c`: корректно `su 0 input keyevent N`.
         * Порядок попыток: root через `su 0`, затем прямой вызов (работает только внутри лаунчера).
         */
        fun keyEvent(code: Int): Boolean {
            val commands = listOf(
                arrayOf("su", "0", "input", "keyevent", code.toString()),
                arrayOf("su", "root", "input", "keyevent", code.toString()),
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
display:flex;align-items:center;justify-content:center;padding:20px}
.app{width:100%;max-width:520px}
h1{font-size:17px;font-weight:600;margin:0 0 4px}
.sub{font-size:12px;opacity:.55;margin-bottom:16px}
h2{font-size:12px;letter-spacing:.8px;text-transform:uppercase;opacity:.5;margin:18px 0 8px}
button{border:0;cursor:pointer;font:inherit;color:#eaf1ff;
background:linear-gradient(180deg,rgba(255,255,255,.16),rgba(255,255,255,.06));
border:1px solid rgba(255,255,255,.16);backdrop-filter:blur(18px);-webkit-backdrop-filter:blur(18px);
border-radius:18px;height:64px;font-size:20px;font-weight:600;box-shadow:0 10px 30px rgba(0,0,0,.35);
transition:transform .08s ease,background .15s ease}
button:active{transform:scale(.95);background:rgba(255,255,255,.22)}
.pad{display:grid;grid-template-columns:repeat(3,1fr);gap:10px}
.sp{visibility:hidden}
.wide{width:100%;height:56px;font-size:16px;margin-top:10px}
.row{display:grid;grid-template-columns:1fr 1fr;gap:10px;margin-top:10px}
.cur{display:grid;grid-template-columns:repeat(3,1fr);gap:10px}
.hint{margin-top:14px;font-size:12px;line-height:1.5;opacity:.5;text-align:center}
.voice{display:flex;gap:10px;margin-top:8px}
.voice input{flex:1;height:56px;border-radius:16px;border:1px solid rgba(255,255,255,.18);
background:rgba(255,255,255,.08);color:#f2f6ff;font-size:16px;padding:0 14px;outline:none}
select{height:56px;border-radius:16px;border:1px solid rgba(255,255,255,.18);background:#111a28;color:#f2f6ff;font-size:15px;padding:0 10px}
#status{position:fixed;left:50%;transform:translateX(-50%);bottom:16px;padding:10px 18px;border-radius:16px;
background:rgba(20,30,45,.9);border:1px solid rgba(255,255,255,.12);font-size:13px;opacity:0;transition:opacity .2s}
</style></head><body><div class="app">
<h1>Мой ТВ бокс</h1><div class="sub">Пульт в браузере телефона</div>

<h2>Навигация</h2>
<div class="pad">
<div class="sp"></div><button onclick="k(19)">▲</button><div class="sp"></div>
<button onclick="k(21)">◀</button><button onclick="k(23)">OK</button><button onclick="k(22)">▶</button>
<div class="sp"></div><button onclick="k(20)">▼</button><div class="sp"></div>
</div>
<div class="hint">Стрелки и OK идут через root (su 0 input keyevent) — работают поверх любого приложения.</div>

<h2>Курсор</h2>
<div class="cur">
<div class="sp"></div><button onclick="cur(0,-1)">▲</button><div class="sp"></div>
<button onclick="cur(-1,0)">◀</button><button onclick="tap()">ТАП</button><button onclick="cur(1,0)">▶</button>
<div class="sp"></div><button onclick="cur(0,1)">▼</button><div class="sp"></div>
</div>
<div class="row">
<button onclick="sw(-1,0)">Свайп ◀</button><button onclick="sw(1,0)">Свайп ▶</button>
</div>
<div class="hint" id="curHint">Курсор: включите службу «Мой ТВ пульт» в Специальных возможностях.</div>

<h2>Голос</h2>
<div class="voice">
<select id="t"><option value="smarttube">SmartTube</option><option value="seena">Seena</option><option value="alpac">Alpac</option></select>
<input id="q" placeholder="Что найти?" />
</div>
<div class="row">
<button onclick="mic()">🎙 Сказать</button><button onclick="send()">Искать</button>
</div>
<div class="hint">Микрофон работает в Chrome (речь распознаёт телефон), запрос уходит на ТВ.</div>

<h2>Громкость и выход</h2>
<button class="wide" onclick="h('/back')">◀ Назад</button>
<button class="wide" onclick="h('/home')">⌂ Домой</button>
<div class="row">
<button onclick="h('/vol?d=-1')">🔉 Тише</button><button onclick="h('/vol?d=1')">🔊 Громче</button>
</div>
<div id="status"></div></div>
<script>
function show(t){const s=document.getElementById('status');s.textContent=t;s.style.opacity=1;
clearTimeout(window._t);window._t=setTimeout(()=>s.style.opacity=0,1600);}
async function j(u){try{const r=await fetch(u);return await r.json()}catch(e){return{ok:false,error:'сеть'}}}
async function k(c){const r=await j('/key?c='+c);show(r.ok?'OK':(r.error||'нет доступа'))}
async function h(u){const r=await j(u);show(r.ok?'OK':(r.error||'ошибка'))}
async function cur(dx,dy){const r=await j('/cursor?dx='+dx+'&dy='+dy);if(!r.ok)show(r.error||'курсор выключен')}
async function tap(){const r=await j('/tap');show(r.ok?'Тап':'курсор выключен')}
async function sw(dx,dy){const r=await j('/swipe?dx='+dx+'&dy='+dy);show(r.ok?'OK':'курсор выключен')}
function send(){const q=document.getElementById('q').value.trim();if(!q){show('Пусто');return}
 h('/voice?t='+document.getElementById('t').value+'&q='+encodeURIComponent(q))}
const SR=window.SpeechRecognition||window.webkitSpeechRecognition;
function mic(){if(!SR){show('Браузер не умеет микрофон — введите текст');return}
 const r=new SR();r.lang='ru-RU';r.interimResults=false;r.maxAlternatives=1;
 r.onresult=e=>{const q=e.results[0][0].transcript;document.getElementById('q').value=q;send()};
 r.onerror=e=>show('Микрофон: '+e.error);r.onstart=()=>show('Говорите…');r.start()}
fetch('/status').then(r=>r.json()).then(s=>{if(!s.cursor)show('Включите службу пульта в Специальных возможностях')});
</script></body></html>
"""
    }
}
