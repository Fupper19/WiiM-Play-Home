#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "$0")"
if ! /usr/bin/python3 -c 'import tkinter; from PIL import Image, ImageTk' >/dev/null 2>&1; then
  sudo apt-get update
  sudo apt-get install -y python3-tk python3-pil python3-pil.imagetk
fi
if ! /usr/bin/python3 -c 'import gi; gi.require_version("Gtk","3.0"); from gi.repository import Gtk' >/dev/null 2>&1; then
  sudo apt-get install -y python3-gi gir1.2-gtk-3.0 || printf 'Proceslinjeikon er valgfrit og kunne ikke installeres.\n'
fi
if ! /usr/bin/python3 -c 'import mutagen' >/dev/null 2>&1; then
  sudo apt-get install -y python3-mutagen || printf 'Musiklængde fra filmetadata er valgfri og kunne ikke installeres.\n'
fi
if ! command -v mpv >/dev/null 2>&1; then
  sudo apt-get update
  sudo apt-get install -y mpv
fi
if ! dpkg-query -W -f='${Status}' tkdnd 2>/dev/null | grep -q "install ok installed"; then
  sudo apt-get install -y tkdnd || printf "Drag and drop is optional.\n"
fi
if ! command -v parec >/dev/null 2>&1 || ! /usr/bin/python3 -c "import numpy" 2>/dev/null; then
  sudo apt-get update
  sudo apt-get install -y pulseaudio-utils python3-numpy
fi
if ! /usr/bin/python3 -c 'import ctypes; ctypes.CDLL("libqrencode.so.4")' 2>/dev/null; then
  sudo apt-get update
  sudo apt-get install -y libqrencode4
fi
base="$HOME/.local/share/wiimplay-home"
mkdir -p "$base" "$HOME/.local/bin" "$HOME/.local/share/applications"
install -m 755 home/wiimhome.py "$base/wiimhome.py"
install -m 644 home/remote.py home/remote.html "$base/"
install -m 644 home/local_music.py "$base/local_music.py"
install -m 644 home/nowplaying.py "$base/nowplaying.py"
install -m 644 home/spectrum.py "$base/spectrum.py"
install -m 644 home/pc_player.py "$base/pc_player.py"
install -m 644 home/i18n.py "$base/i18n.py"
install -m 644 home/extras.py "$base/extras.py"
install -m 755 home/tray.py "$base/tray.py"
mkdir -p "$base/logos"
install -m 644 home/logos/*.png "$base/logos/"
install -m 644 home/wiim_logo.png "$base/wiim_logo.png"
install -m 644 LICENSE "$base/LICENSE"
install -m 644 README-DANSK.md CHANGES.md "$base/"
cat > "$HOME/.local/bin/wiimplay-home" <<'EOF'
#!/usr/bin/env bash
exec /usr/bin/python3 "$HOME/.local/share/wiimplay-home/wiimhome.py" "$@"
EOF
chmod +x "$HOME/.local/bin/wiimplay-home"
cat > "$HOME/.local/share/applications/wiimplay-home.desktop" <<EOF
[Desktop Entry]
Type=Application
Name=Home Audio Player
Comment=Styr WiiM fra Linux
Exec="$HOME/.local/bin/wiimplay-home"
Icon=$base/wiim_logo.png
Terminal=false
Categories=AudioVideo;Audio;Player;
EOF
printf '\nInstalleret. Find Home Audio Player i Linux Mint-menuen.\n'
