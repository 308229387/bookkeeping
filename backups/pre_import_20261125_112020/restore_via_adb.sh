#!/bin/bash
set -euo pipefail
PKG=com.sym.bookkeeping
DIR="$(cd "$(dirname "$0")" && pwd)"
DEV="${1:-$(adb devices | awk 'NR==2{print $1}')}"
if [[ -z "$DEV" || "$DEV" == "List" ]]; then
  echo "No device"; exit 1
fi
adb -s "$DEV" shell am force-stop "$PKG"
adb -s "$DEV" push "$DIR/raw/databases/bookkeeping.db" /data/local/tmp/bookkeeping.db
adb -s "$DEV" shell "run-as $PKG sh -c 'rm -f databases/bookkeeping.db-wal databases/bookkeeping.db-shm; cp /data/local/tmp/bookkeeping.db databases/bookkeeping.db; chmod 660 databases/bookkeeping.db'"
adb -s "$DEV" shell "run-as $PKG mkdir -p files/trade_charts"
for f in "$DIR"/raw/files/trade_charts/*.jpg; do
  name=$(basename "$f")
  adb -s "$DEV" push "$f" /data/local/tmp/"$name"
  adb -s "$DEV" shell "run-as $PKG sh -c 'cp /data/local/tmp/$name files/trade_charts/$name'"
done
adb -s "$DEV" shell am start -n "$PKG/.MainActivity"
echo "Restored from $DIR"
