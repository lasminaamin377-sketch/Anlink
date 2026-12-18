from http.server import BaseHTTPRequestHandler, HTTPServer
import subprocess
import urllib.parse

HTML = """<!DOCTYPE html>
<html>
<head>
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Internal Audio Router</title>
<style>
  body { font-family: sans-serif; background: #121212; color: #eee; padding: 14px; margin: 0; }
  .card { background: #1e1e1e; padding: 12px; border-radius: 8px; margin-bottom: 12px; border: 1px solid #333; }
  label { display: block; font-size: 12px; color: #aaa; margin-bottom: 4px; }
  input { width: 44%; padding: 8px; background: #2c2c2c; border: 1px solid #444; color: #fff; border-radius: 6px; font-size: 15px; margin-bottom: 8px; }
  button { width: 100%; padding: 11px; border: none; border-radius: 6px; font-size: 14px; font-weight: bold; margin-top: 6px; }
  .btn-start { background: #00e676; color: #000; }
  .btn-mon { background: #29b6f6; color: #000; }
  .btn-stop { background: #ff5252; color: #fff; }
  .btn-copy { background: #ffd54f; color: #000; }
  textarea { width: 100%; height: 280px; background: #000; color: #00e676; border: 1px solid #444; border-radius: 6px; padding: 8px; font-family: monospace; font-size: 12px; box-sizing: border-box; }
</style>
</head>
<body>
  <div class="card">
    <label>INPUT (Card / Device)</label>
    <input id="ic" type="number" value="0">
    <input id="id" type="number" value="10">
    <label>OUTPUT (Card / Device)</label>
    <input id="oc" type="number" value="2">
    <input id="od" type="number" value="0">
    <button class="btn-start" onclick="startRoute()">START ROUTE</button>
    <button class="btn-mon" onclick="startMonitor()">MONITOR SAKELAR (CARD 0)</button>
    <button class="btn-stop" onclick="stopAll()">STOP SEMUA</button>
    <button class="btn-copy" onclick="copyLog()">COPY SEMUA LOG</button>
  </div>
  <textarea id="log" readonly>Siap...</textarea>

<script>
let autoScroll = true;
function startRoute() {
  autoScroll = true;
  let ic = document.getElementById('ic').value;
  let id = document.getElementById('id').value;
  let oc = document.getElementById('oc').value;
  let od = document.getElementById('od').value;
  fetch(`/run?cmd=route&ic=${ic}&id=${id}&oc=${oc}&od=${od}`);
}
function startMonitor() {
  autoScroll = true;
  fetch('/run?cmd=monitor');
}
function stopAll() {
  fetch('/stop');
}
function copyLog() {
  let el = document.getElementById('log');
  el.select();
  document.execCommand('copy');
  alert('Log berhasil dicopy!');
}
setInterval(() => {
  fetch('/log').then(r => r.text()).then(t => {
    let el = document.getElementById('log');
    if (el.value !== t) {
      el.value = t;
      if (autoScroll) el.scrollTop = el.scrollHeight;
    }
  });
}, 700);
</script>
</body>
</html>
"""

class Handler(BaseHTTPRequestHandler):
    def log_message(self, format, *args):
        pass

    def do_GET(self):
        parsed = urllib.parse.urlparse(self.path)
        params = urllib.parse.parse_qs(parsed.query)

        if parsed.path == "/":
            self.send_response(200)
            self.send_header("Content-type", "text/html")
            self.end_headers()
            self.wfile.write(HTML.encode())

        elif parsed.path == "/run":
            subprocess.run(["su", "-c", "killall router monitor_mixer 2>/dev/null"])
            cmd = params.get("cmd", [""])[0]
            open("/data/data/com.termux/files/home/audio.log", "w").close()
            if cmd == "route":
                ic, id_, oc, od = params["ic"][0], params["id"][0], params["oc"][0], params["od"][0]
                shell_cmd = f"/data/local/tmp/router {ic} {id_} {oc} {od} > /data/data/com.termux/files/home/audio.log 2>&1"
            else:
                shell_cmd = "/data/local/tmp/monitor_mixer 0 > /data/data/com.termux/files/home/audio.log 2>&1"
            subprocess.Popen(["su", "-c", shell_cmd])
            self.send_response(200); self.end_headers()

        elif parsed.path == "/stop":
            subprocess.run(["su", "-c", "killall router monitor_mixer 2>/dev/null"])
            with open("/data/data/com.termux/files/home/audio.log", "a") as f:
                f.write("\n[DIHENTIKAN]\n")
            self.send_response(200); self.end_headers()

        elif parsed.path == "/log":
            self.send_response(200)
            self.send_header("Content-type", "text/plain")
            self.end_headers()
            try:
                with open("/data/data/com.termux/files/home/audio.log", "r") as f:
                    self.wfile.write(f.read().encode())
            except:
                self.wfile.write(b"Menunggu perintah...")

HTTPServer(("127.0.0.1", 8899), Handler).serve_forever()
