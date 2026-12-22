import tempfile, tkinter as tk, time
from pathlib import Path
from unittest.mock import patch
import wiimhome as w
with tempfile.TemporaryDirectory() as temp, patch.object(w,'CFG',Path(temp)/'settings.json'),patch.object(w.App,'scan'),patch.object(w.App,'poll'):
    root=tk.Tk(); app=w.App(root); app.show_page('local'); root.update_idletasks()
    a=Path(temp)/'song.mp3'; a.write_bytes(b'abc'); b=Path(temp)/'song2.flac'; b.write_bytes(b'def'); app.set_local_files([a,b]); app.local_tree.selection_set('1'); app.ip='192.168.1.20'
    jobs=[]
    def finish():
        work,done,fail=jobs.pop(0); done(work())
    with patch.object(w,'route_address',return_value='127.0.0.1'),patch.object(app,'submit',side_effect=lambda work,done=None,fail=None:jobs.append((work,done,fail))),patch.object(w,'checked',return_value='OK') as cmd:
        app.play_local(False); finish(); assert cmd.call_args.args[1].endswith('/1.flac'); assert app.track.cget('text')=='song2'; assert not app.local_auto
        app.transport('prev'); finish(); assert cmd.call_args.args[1].endswith('/0.mp3'); assert app.track.cget('text')=='song'
        app.transport('next'); finish(); assert cmd.call_args.args[1].endswith('/1.flac'); assert app.track.cget('text')=='song2'
        app.transport('next'); assert not jobs; assert app.local_index==1
        app.local_tree.selection_set('0'); app.play_local(True); finish(); assert app.local_auto and app.local_index==0
        uri=app.local_urls[0]; app.update_player({'status':'play','currentURI':uri,'curpos':'98000','totlen':'100000'},{}); assert app.track.cget('text')=='song'; assert 'Musik på pc' in app.artist.cget('text')
        app.update_player({'status':'stop','currentURI':uri},{}); finish(); assert app.local_index==1 and cmd.call_args.args[1].endswith('/1.flac')
        app.open_mini(); app.mini_prev.state(['!disabled']); app.mini_prev.invoke(); finish(); assert app.local_index==0
        app.mini_next.state(['!disabled']); app.mini_next.invoke(); finish(); assert app.local_index==1
        app.restore_main(); app.transport('prev'); finish(); app.transport('stop'); finish(); assert not app.local_auto
        app.update_player({'status':'play','currentURI':app.local_urls[0],'curpos':'98000','totlen':'100000'},{}); app.update_player({'status':'stop','currentURI':app.local_urls[0]},{}); assert not jobs
        app.play_url(w.DANISH_RADIO[0][2]); finish(); assert app.local_index is None
        app.transport('next'); finish(); assert cmd.call_args.args[1]=='setPlayerCmd:next'
        app.local_tree.selection_set('1'); app.remove_local_files(); assert app.local_files==[a]
    app.close()
print('Local music navigation GUI test OK')
