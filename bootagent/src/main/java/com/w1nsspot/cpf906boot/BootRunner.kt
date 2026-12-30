package com.w1nsspot.cpf906boot

object BootRunner {
    // The long-running boot sequence is detached by the root shell so the
    // BOOT_COMPLETED receiver can finish immediately.
    private val COMMAND = """
SITE=/data/local/tmp/w1nsspot
BB="@@SITE/busybox"
LOG="@@SITE/boot-autostart.log"
PIDFILE="@@SITE/httpd-8090.pid"
mkdir -p "@@SITE"
(
  log() { echo "@@(date '+%Y-%m-%d %H:%M:%S' 2>/dev/null) @@*" >> "@@LOG"; }
  listener_exists() {
    if /system/bin/toybox netstat -lnt 2>/dev/null | grep -E '(^|[.:])8090[[:space:]]' >/dev/null 2>&1; then
      return 0
    fi
    awk 'toupper(@@2) ~ /:1F99@@/ && @@4 == "0A" { found=1 } END { exit !found }' /proc/net/tcp /proc/net/tcp6 2>/dev/null
  }
  log "boot launcher entered"
  i=0
  while [ "@@i" -lt 360 ]; do
    [ "@@(getprop sys.boot_completed 2>/dev/null)" = "1" ] && break
    sleep 1
    i=@@((i+1))
  done
  if [ "@@(getprop sys.boot_completed 2>/dev/null)" != "1" ]; then
    log "ERROR: Android boot timeout; no server started"
    exit 1
  fi
  if [ ! -x "@@BB" ] || [ ! -f "@@SITE/index.html" ]; then
    log "ERROR: site or BusyBox missing; no server started"
    exit 1
  fi
  if listener_exists; then
    log "port 8090 already has a listener; existing server left untouched"
    exit 0
  fi
  rm -f "@@PIDFILE"
  "@@BB" httpd -f -p 8090 -h "@@SITE" </dev/null >> "@@LOG" 2>&1 &
  PID=@@!
  echo "@@PID" > "@@PIDFILE"
  i=0
  while [ "@@i" -lt 20 ]; do
    if listener_exists; then
      log "W1NSSPOT started: pid=@@PID port=8090 root=@@SITE"
      exit 0
    fi
    if ! kill -0 "@@PID" 2>/dev/null; then break; fi
    sleep 1
    i=@@((i+1))
  done
  log "ERROR: BusyBox httpd did not open port 8090; pid=@@PID"
  rm -f "@@PIDFILE"
  exit 1
) </dev/null >> "@@LOG" 2>&1 &
""".replace("@@", 36.toChar().toString())
    fun run() {
        try {
            val p = ProcessBuilder("su", "0", "sh", "-c", COMMAND)
                .redirectErrorStream(true)
                .start()
            p.waitFor()
        } catch (_: Exception) {
        }
    }

    fun start() {
        Thread { run() }.start()
    }
}
