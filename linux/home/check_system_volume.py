"""Integration test. Run only on a private PulseAudio server with a dummy sink."""
import os,subprocess,tempfile,time,tkinter as tk
from pathlib import Path
from unittest.mock import patch
import wiimhome as w
from pc_player import system_volume
if (os.environ.get('PULSE_SERVER')!='tcp:127.0.0.1:24978' or
    subprocess.check_output(['pactl','get-default-sink'],text=True).strip()!='test'):
    raise SystemExit('Requires isolated test sink')
def wait_for(predicate):
    deadline=time.monotonic()+3
    while time.monotonic()<deadline:
        root.update()
        if predicate(): return
        time.sleep(.015)
    raise AssertionError((app.voltext.cget('text'),app.status,system_volume()))
with tempfile.TemporaryDirectory() as folder, patch.object(w,'CFG',Path(folder)/'cfg.json'), patch.object(w.App,'scan'),patch.object(w.App,'poll'),patch.object(w.App,'start_logos'):
    root=tk.Tk()
    app=w.App(root)
    system_volume(23,False)
    app.select_pc()
    wait_for(lambda:app.system_ready and app.vol.get()==23)
    app.open_mini()
    system_volume(71,True)
    wait_for(lambda:app.mini_voltext.cget('text')=='71 %' and app.status['mute']=='1')
    assert app.vol.get()==71 and app.mini_vol.get()==71
    app.mini_mute.invoke()
    wait_for(lambda:system_volume()==(71,False))
    app.mini_vol.set(47)
    wait_for(lambda:system_volume()==(47,False))
    app.restore_main()
    app.vol.set(11); app.vol.set(18); app.vol.set(27)
    wait_for(lambda:system_volume()==(27,False))
    system_volume(0,False)
    wait_for(lambda:app.vol.get()==0)
    with patch.object(app,'refresh_settings'):
        app.select('192.0.2.1')
    app.update_player({'vol':'42'}, {})
    system_volume(66)
    t=time.monotonic()
    wait_for(lambda:time.monotonic()-t>.7)
    assert app.vol.get()==42
    app.close()
print('Desktop volume, mute, mini, rapid changes and independent WiiM controls OK')
