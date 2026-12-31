"""Updates the app on an emulator the way a finger would: from the button on the home screen to the new version."""
import subprocess, sys, re, time, os, threading, http.server, json, hashlib
APP = "com.aistudio.familytravelplanner.pvmkyb"
apks = sys.argv[1:]  # oldest first
os.makedirs("pics/ui-e2e", exist_ok=True)
serving = {}
class H(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        body = serving.get(self.path)
        print("GET", self.path, len(body or b""), flush=True)
        self.send_response(200 if body else 404); self.send_header("Content-Length", str(len(body or b""))); self.end_headers(); self.wfile.write(body or b"")
    def log_message(self, *a): pass
threading.Thread(target=http.server.ThreadingHTTPServer(("127.0.0.1", 8765), H).serve_forever, daemon=True).start()
def adb(*a, **k): return subprocess.run(["adb", *a], capture_output=True, text=True, timeout=120).stdout.replace("\r", "")
def sh(c): return adb("shell", c)
n = 0
def pic(name):
    global n; n += 1
    open(f"pics/ui-e2e/{n:02d}_{name}.png", "wb").write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
def nodes():
    for _ in range(6):
        sh("rm -f /sdcard/w.xml")
        if "dumped" in sh("uiautomator dump /sdcard/w.xml 2>&1"):
            out = []
            for m in re.finditer(r"<node [^>]*>", sh("cat /sdcard/w.xml")):
                g = dict(re.findall(r'([\w-]+)="([^"]*)"', m.group(0))); b = list(map(int, re.findall(r"\d+", g.get("bounds", "[0,0][0,0]"))))
                out.append((g.get("text") or g.get("content-desc") or "", (b[0]+b[2])//2, (b[1]+b[3])//2, g))
            return out
        time.sleep(2)
    return []
def find(pattern, ns=None):
    return next((x for x in (ns if ns is not None else nodes()) if re.fullmatch(pattern, x[0])), None)
def tap(x): sh(f"input tap {x[1]} {x[2]}")
def version(): return re.search(r"versionName=(\S+)", sh(f"dumpsys package {APP}")).group(1)
def offer(apk, v):
    b = open(apk, "rb").read()
    base = "http://127.0.0.1:8765"
    serving.clear()
    serving["/travel-planner.apk"] = b
    serving["/travel-planner.apk.sha256"] = (hashlib.sha256(b).hexdigest() + "  travel-planner.apk").encode()
    serving["/latest.json"] = json.dumps({"tag_name": "v" + v, "name": v, "body": open("RELEASE_NOTES.md").read(), "html_url": base, "published_at": "", "assets": [
        {"name": "travel-planner.apk", "browser_download_url": base + "/travel-planner.apk", "size": len(b)},
        {"name": "travel-planner.apk.sha256", "browser_download_url": base + "/travel-planner.apk.sha256", "size": 90}]}).encode()
adb("wait-for-device"); sh("setprop debug.hwui.renderer skiagl"); print("renderer", sh("getprop debug.hwui.renderer; getprop ro.hwui.use_vulkan")); sh("wm size 1080x2280"); sh("wm density 420")
print(adb("install", apks[0]))
adb("reverse", "tcp:8765", "tcp:8765")
for p in ["POST_NOTIFICATIONS", "ACCESS_COARSE_LOCATION", "ACCESS_FINE_LOCATION"]: sh(f"pm grant {APP} android.permission.{p}")
names = [os.path.basename(a)[:-4] for a in apks]
first = True
sh("logcat -c")
stream = open("/tmp/stream.txt", "wb"); subprocess.Popen(["adb", "logcat"], stdout=stream)
import atexit
def last_words():
    if subprocess.run(["adb", "get-state"], capture_output=True, text=True).stdout.strip() != "device":
        print("EMULATOR GONE"); print("\n".join(open("/tmp/stream.txt", errors="replace").read().split("\n")[-160:]))
atexit.register(last_words)
for apk, v in zip(apks[1:], names[1:]):
    offer(apk, v)
    before = version(); print("STEP from", before, "to", v, flush=True)
    sh(f"am start -W -n {APP}/com.example.MainActivity")
    for t in range(12): time.sleep(1); print("ALIVE", t, adb("get-state").strip(), sh(f"pidof {APP}").strip(), flush=True)
    if first:
        for _ in range(60):
            ns = nodes(); s = find("Start .*|旅をはじめる.*", ns)
            if s: tap(s); break
            x = find("Next|次へ進む", ns)
            if x: tap(x)
            else: sh("input swipe 540 1700 540 700 300")
            time.sleep(3)
        time.sleep(12)
    else:
        assert not find("STEP .*"), "asks for the first setup again"
    pressed = None
    for _ in range(12):
        ns = nodes(); pressed = find("Update now|更新する", ns)
        if pressed and pressed[2] < 1850: break
        pressed = None; sh("input swipe 540 1500 540 900 400"); time.sleep(2)
    pic("home")
    if not pressed:
        print([x[0] for x in ns if x[0]]); print(sh("logcat -d | tail -150")); sys.exit("no update button")
    tap(pressed); asked = asked_source = False
    for i in range(40):
        time.sleep(3)
        if version() == v: break
        ns = nodes(); words = [x[0] for x in ns if x[0]]
        print("SEES", i, words[:14], flush=True)
        if i < 6 or i % 5 == 0: pic(f"after{i}")
        s = find("(?i)settings", ns); u = find("(?i)update( anyway)?|install", ns)
        allow = find("Allow from this source", ns)
        # As soon as the switch is on, the phone asks its question over that page by itself.
        if allow and not asked_source:
            tap(allow); time.sleep(3); pic("allowed"); asked = asked_source = True
        elif allow:
            sh("input keyevent BACK")
        elif u and u[3].get("package") != APP: tap(u); asked = True
        elif s and s[3].get("package") != APP: tap(s); asked = True
    print("RESULT", before, "->", version(), "asked" if asked else "without a question", flush=True)
    if version() != v:
        print(sh("logcat -d | grep -iE 'installer|travel|PackageManager|FATAL' | tail -120")); sys.exit("not updated")
    first = False
    time.sleep(4); pic("updated")
sh(f"am start -W -n {APP}/com.example.MainActivity"); time.sleep(12)
ns = nodes(); pic("end"); print("END", [x[0] for x in ns if x[0]][:30])
assert not find("STEP .*", ns), "the first setup came again"
bad = sh("logcat -d | grep -E 'FATAL EXCEPTION|ANR in " + APP + "' -A 20"); print(bad); assert not bad.strip()
print("UPDATE OK")
