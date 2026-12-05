pid="$1"
dmg="$2"
app="$3"

while kill -0 "$pid" 2>/dev/null; do sleep 0.2; done

fallback() {
  open "$dmg"
  exit 1
}

mnt="$(mktemp -d "${TMPDIR:-/tmp}/chatone-mount.XXXXXX")" || fallback
if ! hdiutil attach "$dmg" -nobrowse -noautoopen -noverify -quiet -mountpoint "$mnt"; then
  rmdir "$mnt" 2>/dev/null
  fallback
fi

detach() {
  hdiutil detach "$mnt" -quiet -force >/dev/null 2>&1
  rmdir "$mnt" 2>/dev/null
}

src="$(find "$mnt" -maxdepth 1 -type d -name '*.app' -print | head -n 1)"
stage="$app.updating"
old="$app.previous"
rm -rf "$stage" "$old"

if [ -z "$src" ] || ! ditto "$src" "$stage"; then
  rm -rf "$stage"
  detach
  fallback
fi

if ! mv "$app" "$old"; then
  rm -rf "$stage"
  detach
  fallback
fi

if ! mv "$stage" "$app"; then
  mv "$old" "$app"
  rm -rf "$stage"
  detach
  fallback
fi

rm -rf "$old"
detach
rm -f "$dmg"
rmdir "$(dirname "$dmg")" 2>/dev/null
open "$app"
