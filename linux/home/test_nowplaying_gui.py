import os,subprocess,tempfile,tkinter as tk
from unittest.mock import patch,Mock
from pathlib import Path
import wiimhome as w
from PIL import Image
import nowplaying as np
assert np.song('DR P3','A – B','')==('A','B')
assert np.song('DR P3','Title','Artist')==('Artist','Title')
with tempfile.TemporaryDirectory() as tmp, patch.object(w,'CFG',Path(tmp)/'config'),patch.object(w.App,'scan'),patch.object(w.App,'poll'),patch.object(w.App,'start_logos'):
    root=tk.Tk(); errors=[]; root.report_callback_exception=lambda *args:errors.append(args)
    app=w.App(root); root.geometry('1200x900+0+0'); root.update()
    app.ip='192.0.2.1'
    calls=[]
    with patch.object(app,'submit',side_effect=lambda work,done,fail:calls.append((work,done,fail))):
        def song(title):
            app.update_player({'status':'play','currentURI':w.DANISH_RADIO[3][2],'vol':'38'}, {'title':title})
        song('Artist - First')
        old=calls[-1][1]
        song('Kunstner - En ny sang')
        old(Image.new('RGB',(90,90)))
        assert app.album_image is None
        calls[-1][1](Image.new('RGB',(200,200),'blue'))
        assert app.album_image is not None and app.song_info==('Kunstner','En ny sang')
        assert app.radio_album_art.width()==130 and app.radio_album_art.height()==130
        for width in (1000,1200):
            root.geometry(f"{width}x800"); root.update()
            assert app.radio_album.winfo_height()>=130 and app.vol.winfo_ismapped()
            assert app.radio_album.winfo_rooty()+130<=app.vol.winfo_rooty()
        app.toggle_full(); root.update()
        for i in range(4):
            app.graph_box.current(i); app.graph_box.event_generate('<<ComboboxSelected>>'); root.update()
            assert app.graph==i and app.full_wave.find_withtag('wave')
        root.after(300,root.quit); root.mainloop()
        assert app.full_cover and app.full_logo
        assert app.full_cover.width()==min(300,int(app.full_body.winfo_height()*.47))
        app.exit_full()
        song('DR P4 Syd')
        assert app.album_image is None and app.song_info==('','')
        app.toggle_full(); root.update(); root.after(300,root.quit); root.mainloop()
        if os.getenv('SNAP'): subprocess.run(['import','-window',str(app.full.winfo_id()),'/tmp/full.png'],check=True)
        app.full.event_generate('<Escape>'); root.update()
        assert app.full is None
        if os.getenv('SNAP'): subprocess.run(['import','-window',str(root.winfo_id()),'/tmp/home16.png'],check=True)
        app.pc_mode=True; app.pc.process=Mock()
        with patch.object(app.pc,'poll',return_value={'state':'playing','metadata':{'icy-title':'Band - Titel'}}):
            app.pc_refresh()
            assert app.song_info==('Band','Titel')
        app.pc.process=None
    app.close()
    assert not errors,errors
print('Artwork, stale replies, fullscreen, graphics and metadata OK')
import json
record={'title':'Sang','artist-credit':[{'name':'Band'}],'releases':[{'id':'12345678-1234-1234-1234-123456789012','status':'Official'}]}
with patch.object(np,'store_cover',return_value=None),patch.object(np,'get',side_effect=[json.dumps({'recordings':[record]}).encode(),Path(w.__file__).with_name('wiim_logo.png').read_bytes()]) as get:
    assert np.lookup('Band','Sang') is not None
    assert get.call_count==2 and get.call_args.args[0].endswith('/front-250')
print('Simulated cover lookup OK')
