"""Exercise the actual Tk visualization with simulated WiiM status."""
import tkinter as tk
from unittest.mock import patch
import wiimhome as w

root=tk.Tk()
with patch.object(w.App,'scan'), patch.object(w.App,'poll'):
    app=w.App(root); app.ip='192.168.1.10'; root.update()
    mini='192.168.1.11'; other='192.168.1.12'
    app.devices={'Stue • '+app.ip:app.ip,'Mini • '+mini:mini,'Pro • '+other:other}
    app.render_group({'follower':False,'master':app.ip,'members':{mini:{'name':'Mini'}},'info':{}})
    url=w.DANISH_RADIO[10][2]
    app.update_player({'status':'play','currentURI':url},{}); root.update_idletasks()
    assert app.playback=='playing' and app.wave_timer is not None
    assert 'Afspiller' in app.playback_label.cget('text')
    assert app.quick_radio_marks['NOVA'].cget('text')=='●'
    assert app.fixed_radio.set('10','name').startswith('●')
    assert 'Gruppe aktiv' in app.group_tree.set(mini,'playback')
    assert app.group_tree.set(other,'playback')=='—'
    assert '2 enheder' in app.group_playback.cget('text')
    old=app.wave_phase; before=[app.wave.coords(i) for i in app.wave.find_withtag('wave')]
    root.after(180,root.quit); root.mainloop()
    assert app.wave_phase>old and before!=[app.wave.coords(i) for i in app.wave.find_withtag('wave')]
    app.radio_search.set('nova'); assert app.fixed_radio.set('10','name').startswith('●')
    app.update_player({'status':'pause','currentURI':url},{})
    assert app.wave_timer is None and app.playback=='paused'
    assert app.fixed_radio.set('10','name')=='NOVA' and app.quick_radio_marks['NOVA'].cget('text')==' '
    assert app.group_tree.set(mini,'playback')=='—'
    app.update_player({'status':'play','currentURI':url},{})
    app.connection('offline'); assert app.wave_timer is None and app.playback=='offline' and not app.group_playback.cget('text')
    for value,expected in [('stop','stopped'),('loading','buffering'),('','unknown')]:
        app.update_player({'status':value},{})
        assert app.playback==expected and app.wave_timer is None
    app.radio_search.set(''); app.update_player({'status':'play','currentURI':w.DANISH_RADIO[2][2]}, {})
    assert app.quick_radio_marks['DR P3'].cget('text')=='●' and app.quick_radio_marks['NOVA'].cget('text')==' '
    with patch.object(app,'refresh_group') as refresh:
        app.auto_group_refresh(); refresh.assert_called_once()
    app.close()
print('Visualizer GUI tests OK')
