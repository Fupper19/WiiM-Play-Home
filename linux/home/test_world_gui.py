import tempfile, tkinter as tk
from pathlib import Path
from unittest.mock import patch
import wiimhome as w
with tempfile.TemporaryDirectory() as temp, patch.object(w,'CFG',Path(temp)/'settings.json'),patch.object(w.App,'scan'),patch.object(w.App,'poll'):
    root=tk.Tk(); app=w.App(root); app.show_page('radio'); root.update_idletasks()
    assert len(app.fixed_radio.get_children())==51
    app.radio_country.set('Sverige'); assert len(app.fixed_radio.get_children())==6
    app.radio_search.set('P1'); assert len(app.fixed_radio.get_children())==1
    iid=app.fixed_radio.get_children()[0]; app.fixed_radio.selection_set(iid)
    assert app.selected_fixed_radio()[0]=='SR P1'
    app.favorite_fixed_radio(); assert ['SR P1',w.WORLD_RADIO['SE'][0][2]] in app.cfg['radio']
    app.ip='192.168.1.20'
    jobs=[]
    with patch.object(app,'submit',side_effect=lambda work,done,fail:jobs.append((work,done,fail))),patch.object(w,'checked',return_value='OK') as cmd:
        app.play_fixed_radio(); work,done,fail=jobs.pop(); done(work()); cmd.assert_called_once_with(app.ip,'setPlayerCmd:play:'+w.WORLD_RADIO['SE'][0][2])
    assert app.cover_station=='SR P1' and 'Sverige' in app.artist.cget('text')
    app.update_player({'status':'play','currentURI':w.WORLD_RADIO['SE'][0][2]}, {})
    assert app.fixed_radio.item(iid,'tags')==('playing',)
    app.reset_radio_filter(); assert len(app.fixed_radio.get_children())==51
    app.radio_country.set('Danmark'); assert len(app.fixed_radio.get_children())==19
    app.close()
print('World radio GUI tests OK')
