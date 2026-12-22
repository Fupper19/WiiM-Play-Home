"""Compact player uses the same device, status, artwork and command queue."""
import tempfile
from pathlib import Path
import tkinter as tk
from unittest.mock import patch
import wiimhome as w

with tempfile.TemporaryDirectory() as temp, patch.object(w,'CFG',Path(temp)/'settings.json'), patch.object(w.App,'scan'), patch.object(w.App,'poll'):
    root=tk.Tk(); app=w.App(root); root.update()
    app.open_mini(); root.update()
    assert root.state()=='withdrawn' and app.mini.state()=='normal'
    assert app.mini_play.instate(['disabled']) and app.mini_vol.instate(['disabled'])
    win=app.mini; app.open_mini(); assert app.mini is win
    app.ip='192.168.1.10'; url=w.DANISH_RADIO[10][2]
    app.device_name.config(text='WiiM Mini')
    app.update_player({'status':'play','currentURI':url,'vol':'25'},{}); root.after(190,root.quit); root.mainloop()
    assert app.mini_track.cget('text')=='NOVA' and app.mini_art is not None
    assert app.mini_art.width()==76 and 'Afspiller' in app.mini_status.cget('text')
    assert app.mini_vol.instate(['!disabled']) and round(app.mini_vol.get())==25
    assert app.mini_voltext.cget('text')=='25 %'
    before=[app.mini_wave.coords(i) for i in app.mini_wave.find_withtag('wave')]
    root.after(190,root.quit); root.mainloop()
    assert before!=[app.mini_wave.coords(i) for i in app.mini_wave.find_withtag('wave')]
    with patch.object(app,'submit') as submit, patch.object(w,'checked',return_value='OK') as checked:
        app.mini_plus.invoke(); assert app.volume_pending==27 and round(app.vol.get())==27
        app.mini_vol.set(32); assert app.volume_pending==32 and round(app.vol.get())==32
        root.after_cancel(app.volume_timer); app.send_volume()
        work,done,fail=submit.call_args.args; done(work()); checked.assert_called_once_with(app.ip,'setPlayerCmd:vol:32')
    with patch.object(app,'transport') as transport:
        app.mini_play.invoke(); transport.assert_called_once_with('onepause')
    app.mini_pin.set(False); app.set_mini_pin(); assert app.cfg['mini_topmost'] is False
    app.update_player({'status':'pause','currentURI':url,'vol':'32'},{}); root.after(190,root.quit); root.mainloop()
    assert 'Pause' in app.mini_status.cget('text') and app.wave_timer is None
    before=[app.mini_wave.coords(i) for i in app.mini_wave.find_withtag('wave')]
    root.after(190,root.quit); root.mainloop()
    assert before==[app.mini_wave.coords(i) for i in app.mini_wave.find_withtag('wave')]
    app.fixed_volume=True; app.volume_controls(); root.after(190,root.quit); root.mainloop(); assert app.mini_vol.instate(['disabled'])
    app.connection('offline'); root.after(190,root.quit); root.mainloop(); assert app.mini_play.instate(['disabled']) and 'mistet' in app.mini_status.cget('text')
    app.restore_main(); root.update(); assert app.mini is None and app.mini_timer is None and root.state()=='normal'
    app.open_mini(); root.update(); assert not app.mini_pin.get(); app.close()
print('Mini player GUI tests OK')
