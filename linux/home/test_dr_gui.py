import os,json,tempfile,tkinter as tk, time
from pathlib import Path
from unittest.mock import patch
import wiimhome as w
import nowplaying as np
from PIL import Image
assert np.stream_song('DR P3',{'icy-title':'DR P3 | Band – Titel','artist':'P3'})==('Band','Titel')
assert np.stream_song('DR P3',{'icy-title':'DR P3','title':'Titel med Band'})==('Band','Titel')
with patch.object(np,'get',side_effect=[json.dumps({'results':[{'artistName':'Band','trackName':'Titel','artworkUrl100':'https://is1-ssl.mzstatic.com/image.jpg'}]}).encode(),Path(w.__file__).with_name('wiim_logo.png').read_bytes()]):
    assert np.lookup('Band','Titel')
with tempfile.TemporaryDirectory() as tmp, patch.object(w,'CFG',Path(tmp)/'config'),patch.object(w.App,'scan'),patch.object(w.App,'poll'),patch.object(w.App,'start_logos'):
    root=tk.Tk(); app=w.App(root)
    app.pc_mode=True; app.radio_current='DR P3'; app.set_playback('playing')
    calls=[]
    with patch.object(app,'submit',side_effect=lambda work,done,fail:calls.append((work,done,fail))):
        app.pc_radio_track('DR P3',{})
        assert 'Afventer' in app.radio_album.cget('text')
        calls.pop()[1](('Band','Titel',time.time()+30))
        app.pc_radio_track('DR P3',{})
        assert app.song_info==('Band','Titel')
        calls.pop()[2]('Timeout')
        assert 'igen' in app.radio_album.cget('text')
        app.pc_radio_track('DR P3',{})
        assert not calls
        app.cover_retry=0
        app.pc_radio_track('DR P3',{})
        work,done,_=calls.pop()
        done(work())
        assert app.album_image is not None and app.art is app.radio_album_art
        assert app.art.width()==w.MAIN_ART_SIZE
        app.set_playback('stopped')
        assert app.art is app.station_icon('DR P3',w.MAIN_ART_SIZE)
        app.set_playback('playing')
        app.radio_current='DR P4 Syd'
        app.pc_radio_track('DR P4 Syd',{})
        assert app.album_image is None
        app.online_covers.set(False); app.toggle_covers(); calls.clear()
        app.pc_radio_track('DR P4 Syd',{'icy-title':'Band - Titel'})
        assert not calls
    app.close()
print('DR desktop, artwork, retry, station change and opt-out OK')
