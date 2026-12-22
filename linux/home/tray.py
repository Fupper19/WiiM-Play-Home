#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Optional Cinnamon/X11 status icon. Parent app owns all network operations."""
import sys, threading
from i18n import tr, set_language
set_language(sys.argv[1] if len(sys.argv)>1 else 'da')
from pathlib import Path
try:
    import gi
    gi.require_version('Gtk','3.0')
    from gi.repository import Gtk, GLib
    if not Gtk.init_check()[0]: raise RuntimeError('No display')
except Exception:
    sys.exit(1)

def send(action): print(action,flush=True)
menu=Gtk.Menu()
for title,action in [('Vis Home Audio Player','show'),('Miniafspiller','mini'),('Afspil / pause','play'),('Stop','stop'),('Lydstyrke +','plus'),('Lydstyrke −','minus'),('Afslut program','quit')]:
    item=Gtk.MenuItem(label=tr(title)); item.connect('activate',lambda _,a=action:send(a)); menu.append(item)
menu.show_all()
# Gtk.StatusIcon is supported by Cinnamon's XEmbed status area. Do not hide the
# main window unless the panel actually embeds the icon.
icon=Gtk.StatusIcon.new_from_file(str(Path(__file__).with_name('wiim_logo.png')))
icon.set_tooltip_text('Home Audio Player'); icon.set_visible(True)
icon.connect('activate',lambda _:send('show'))
icon.connect('popup-menu',lambda obj,button,time:menu.popup(None,None,Gtk.StatusIcon.position_menu,obj,button,time))
checks=0; ready=False
def check():
    global checks,ready
    checks+=1
    if icon.is_embedded():
        if not ready: send('ready'); ready=True
    elif ready or checks>=15: Gtk.main_quit(); return False
    return True
GLib.timeout_add(250,check)
def parent_watch():
    sys.stdin.read(); GLib.idle_add(Gtk.main_quit)
threading.Thread(target=parent_watch,daemon=True).start()
Gtk.main()
