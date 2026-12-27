import os,tkinter as tk, tempfile, subprocess,time
from pathlib import Path
from unittest.mock import patch
import wiimhome as w
import numpy as np
if os.getenv('PULSE_SERVER')!='tcp:127.0.0.1:24978' or subprocess.check_output(['pactl','get-default-sink'],text=True).strip()!='test': raise SystemExit('Requires isolated test sink')
def wait_for(predicate):
    end=time.monotonic()+5
    while time.monotonic()<end:
        root.update()
        if predicate(): return
        time.sleep(.01)
    raise AssertionError(app.bands)
with tempfile.TemporaryDirectory() as tmp, patch.object(w,'CFG',Path(tmp)/'config'),patch.object(w.App,'scan'),patch.object(w.App,'poll'),patch.object(w.App,'start_logos'),patch.object(w.App,'pc_refresh'):
    root=tk.Tk(); app=w.App(root); root.geometry('1200x900+0+0'); root.update()
    app.show_page('radio'); app.fixed_radio.selection_set('3')
    app.ip='192.0.2.1'
    with patch.object(app,'submit') as submit,patch.object(app,'error'):
        app.play_fixed_radio(); submit.call_args.args[2]('failure'); assert app.current_page=='radio'
        app.play_fixed_radio(); submit.call_args.args[1]('OK'); assert app.current_page=='home'
    app.select_pc(); app.show_page('favorites'); app.cfg['radio']=[['P4',w.DANISH_RADIO[3][2]]]; app.refresh_radio(); app.rlist.selection_set('0')
    with patch.object(app.pc,'start'):
        app.radio_selected()
    assert app.current_page=='home' and app.cover_station=='DR P4 Syd'
    app.set_playback('playing')
    def send(freq):
        t=np.arange(24000*3)/24000
        signal=np.sin(t*2*np.pi*freq)*.6+np.random.default_rng(42).normal(0,.14,len(t))
        path=Path(tmp)/'signal.raw'; path.write_bytes((np.clip(signal,-1,1)*32767).astype('<i2').tobytes())
        return subprocess.Popen(['pacat','--raw','--rate=24000','--channels=1','--format=s16le','--latency-msec=50',str(path)])
    low=send(110)
    wait_for(lambda:app.bands is not None and max(app.bands)>.75 and np.argmax(app.bands)<16)
    if os.getenv('SNAP'): subprocess.run(['import','-window',str(root.winfo_id()),os.environ['SNAP']],check=True)
    low.terminate(); low.wait()
    high=send(5000)
    wait_for(lambda:np.argmax(app.bands)>35)
    app.open_mini(); root.update()
    assert app.mini_wave.find_withtag('wave')
    high.terminate(); high.wait()
    app.set_playback('paused'); assert app.spectrum.proc is None and app.bands is None
    app.close()
print('Radio home, favorites, failure, bass, treble, mini, pause OK')
