package com.w1nsspot.cpf906boot

import java.io.File

object BootRunner {
    private const val COMMAND = """
SITE=/data/local/tmp/w1nsspot
BB="$SITE/busybox"
LOG="$SITE/boot-autostart.log"
mkdir -p "$SITE"
echo "$(date) boot event received" >> "$LOG"
i=0
while [ "$i" -lt 180 ]; do
  [ "$(getprop sys.boot_completed)" = "1" ] && break
  sleep 2
  i=$((i+1))
done
if [ "$(getprop sys.boot_completed)" != "1" ]; then
  echo "$(date) ERROR: Android boot timeout" >> "$LOG"
  exit 1
fi
if [ ! -x "$BB" ] || [ ! -f "$SITE/index.html" ]; then
  echo "$(date) ERROR: site or BusyBox missing" >> "$LOG"
  exit 1
fi
if awk 'toupper($2) ~ /:1F99$/ && $4 == "0A" { found=1 } END { exit !found }' /proc/net/tcp /proc/net/tcp6 2>/dev/null; then
  echo "$(date) port 8090 already listening; no duplicate started" >> "$LOG"
  exit 0
fi
"$BB" httpd -p 8090 -h "$SITE" >> "$LOG" 2>&1
sleep 2
if awk 'toupper($2) ~ /:1F99$/ && $4 == "0A" { found=1 } END { exit !found }' /proc/net/tcp /proc/net/tcp6 2>/dev/null; then
  echo "$(date) W1NSSPOT httpd started on 8090" >> "$LOG"
else
  echo "$(date) ERROR: httpd did not bind 8090" >> "$LOG"
fi
"""
    fun start() {
        Thread {
            try {
                val p = ProcessBuilder("su", "0", "sh", "-c", COMMAND)
                    .redirectErrorStream(true)
                    .start()
                p.waitFor()
            } catch (_: Exception) {
            }
        }.start()
    }
}
