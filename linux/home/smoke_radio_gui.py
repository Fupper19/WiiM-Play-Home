import tkinter as tk
from unittest.mock import patch
import wiimhome as w
root=tk.Tk()
with patch.object(w.App,'scan'),patch.object(w.App,'poll'):
    app=w.App(root); app.ip='192.168.1.20'; root.update_idletasks()
    app.update_player({'status':'play','currentURI':w.DANISH_RADIO[0][2]}, {})
    assert app.cover_station=='DR P1' and app.cover.cget('image') and app.track.cget('text')=='DR P1'
    app.update_player({'status':'play','currentURI':w.DANISH_RADIO[2][2]}, {})
    assert app.cover_station=='DR P3'
    app.update_player({'status':'play','currentURI':'https://example.org/song.mp3','Title':'Song'}, {})
    assert app.cover_station is None and app.track.cget('text')=='Song'
    jobs=[]
    with patch.object(app,'submit',side_effect=lambda work,done,fail:jobs.append((work,done,fail))),patch.object(w,'checked',return_value='OK'):
        app.play_url(w.DANISH_RADIO[9][2]); work,done,fail=jobs.pop(); done(work())
    assert app.cover_station=='Radio Als' and app.track.cget('text')=='Radio Als'
    app.update_player({'status':'play'}, {'title':'En sang'})
    assert app.cover_station=='Radio Als' and 'En sang' in app.artist.cget('text')
    assert app.fixed_radio.item('9','image')
    app.close()
print('Radio GUI tests OK')
