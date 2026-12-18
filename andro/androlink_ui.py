from http.server import BaseHTTPRequestHandler, HTTPServer
import subprocess
import urllib.parse
import json

CFG_PATH = "/data/local/tmp/matrix.cfg"
LOG_PATH = "/data/data/com.termux/files/home/androlink.log"

matrix_state = [[1.0 if r == c else 0.0 for c in range(8)] for r in range(8)]

def save_matrix():
    lines = []
    for in_p in range(8):
        for out_p in range(8):
            g = matrix_state[in_p][out_p]
            if g > 0:
                lines.append(f"{in_p} {out_p} {g}")
    content = "\n".join(lines) + "\n"
    subprocess.run(["su", "-c", f"printf '{content}' > {CFG_PATH}"])

HTML = """<!DOCTYPE html>
<html>
<head>
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>AndroLink Pro Patchbay</title>
<style>
  body { font-family: sans-serif; background: #0f1115; color: #e0e0e0; padding: 12px; margin: 0; }
  h3 { color: #00e676; margin: 4px 0 12px 0; letter-spacing: 1px; }
  .bar { display: flex; gap: 8px; margin-bottom: 12px; }
  button { flex: 1; padding: 12px; border: none; border-radius: 6px; font-weight: bold; font-size: 13px; cursor: pointer; }
  .start { background: #00e676; color: #000; }
  .stop { background: #ff5252; color: #fff; }
  .reset { background: #424242; color: #fff; }
  table { width: 100%; border-collapse: collapse; background: #181b20; table-layout: fixed; }
  th, td { border: 1px solid #2c313a; text-align: center; height: 38px; font-size: 12px; }
  th { background: #22262e; color: #90caf9; }
  .row-hdr { background: #22262e; color: #ffcc80; font-weight: bold; }
  .cell { cursor: pointer; background: #14161a; transition: 0.1s; }
  .cell.on { background: #00e676; color: #000; font-weight: bold; }
  pre { background: #000; color: #00e676; padding: 10px; border-radius: 6px; font-size: 11px; height: 110px; overflow-y: auto; margin-top: 12px; }
</style>
</head>
<body>
  <h3>ANDROLINK 8x8 PATCHBAY</h3>
  <div class="bar">
    <button class="start" onclick="ctrl('start')">START ENGINE</button>
    <button class="stop" onclick="ctrl('stop')">STOP ENGINE</button>
    <button class="reset" onclick="ctrl('clear')">PUTUS SEMUA</button>
  </div>
  <table>
    <thead>
      <tr>
        <th>IN \\ OUT</th>
        <th>O0</th><th>O1</th><th>O2</th><th>O3</th>
        <th>O4</th><th>O5</th><th>O6</th><th>O7</th>
      </tr>
    </thead>
    <tbody id="grid"></tbody>
  </table>
  <pre id="log">Siap...</pre>

<script>
let state = [];

function render() {
  let tbody = document.getElementById('grid');
  tbody.innerHTML = '';
  for (let r = 0; r < 8; r++) {
    let tr = document.createElement('tr');
    let th = document.createElement('td');
    th.className = 'row-hdr';
    th.textContent = 'IN ' + r;
    tr.appendChild(th);

    for (let c = 0; c < 8; c++) {
      let td = document.createElement('td');
      let active = state[r][c] > 0;
      td.className = 'cell' + (active ? ' on' : '');
      td.textContent = active ? 'ON' : '-';
      td.onclick = () => toggle(r, c);
      tr.appendChild(td);
    }
    tbody.appendChild(tr);
  }
}

function toggle(r, c) {
  state[r][c] = state[r][c] > 0 ? 0.0 : 1.0;
  render();
  fetch(`/toggle?r=${r}&c=${c}&v=${state[r][c]}`);
}

function ctrl(action) {
  fetch(`/ctrl?a=${action}`).then(() => loadState());
}

function loadState() {
  fetch('/state').then(r => r.json()).then(data => {
    state = data;
    render();
  });
}

setInterval(() => {
  fetch('/log').then(r => r.text()).then(t => {
    document.getElementById('log').textContent = t;
  });
}, 800);

let tc=0,lk="",tt=null;const INF=["Ch1 L (Media/App Utama)","Ch2 R (Media/App Utama)","Ch3 L (Mic Fisik / Game)","Ch4 R (Mic Fisik / Game)","Ch5 L (USB Audio / Aux)","Ch6 R (USB Audio / Aux)","Ch7 L (Monitor / Cadangan)","Ch8 R (Monitor / Cadangan)"];document.addEventListener("click",e=>{let t=e.target.textContent.trim();if((t.startsWith("IN ")||t.startsWith("O"))&&t.length<=4){if(lk!==t){tc=0;lk=t;}tc++;clearTimeout(tt);tt=setTimeout(()=>tc=0,600);if(tc===3){tc=0;let n=parseInt(t.slice(-1));alert(t+" -> Card 2 ("+(t[0]=="I"?"pcmC2D1c":"pcmC2D0p")+") : "+INF[n]);}}});
loadState();
</script>
</body>
</html>
"""

class Handler(BaseHTTPRequestHandler):
    def log_message(self, format, *args):
        pass

    def do_GET(self):
        global matrix_state
        parsed = urllib.parse.urlparse(self.path)
        params = urllib.parse.parse_qs(parsed.query)

        if parsed.path == "/":
            self.send_response(200)
            self.send_header("Content-type", "text/html")
            self.end_headers()
            self.wfile.write(HTML.encode())

        elif parsed.path == "/state":
            self.send_response(200)
            self.send_header("Content-type", "application/json")
            self.end_headers()
            self.wfile.write(json.dumps(matrix_state).encode())

        elif parsed.path == "/toggle":
            r = int(params["r"][0])
            c = int(params["c"][0])
            v = float(params["v"][0])
            matrix_state[r][c] = v
            save_matrix()
            self.send_response(200); self.end_headers()

        elif parsed.path == "/ctrl":
            act = params["a"][0]
            if act == "start":
                save_matrix()
                subprocess.run(["su", "-c", "killall androlink_engine 2>/dev/null"])
                open(LOG_PATH, "w").close()
                subprocess.Popen(["su", "-c", f"/data/local/tmp/androlink_engine {CFG_PATH} > {LOG_PATH} 2>&1"])
            elif act == "stop":
                subprocess.run(["su", "-c", "killall androlink_engine 2>/dev/null"])
                with open(LOG_PATH, "a") as f: f.write("[ENGINE DIMATIKAN]\n")
            elif act == "clear":
                matrix_state = [[0.0 for _ in range(8)] for _ in range(8)]
                save_matrix()
            self.send_response(200); self.end_headers()

        elif parsed.path == "/log":
            self.send_response(200)
            self.send_header("Content-type", "text/plain")
            self.end_headers()
            try:
                with open(LOG_PATH, "r") as f:
                    self.wfile.write(f.read().encode())
            except:
                self.wfile.write(b"Menunggu START ENGINE...")

save_matrix()
HTTPServer(("127.0.0.1", 8899), Handler).serve_forever()
