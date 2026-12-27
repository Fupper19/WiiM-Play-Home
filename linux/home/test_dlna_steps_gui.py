from pathlib import Path
from unittest.mock import patch
import tempfile, tkinter as tk
import wiimhome as w
with tempfile.TemporaryDirectory() as tmp, patch.object(w,'CFG',Path(tmp)/'config'),patch.object(w.App,'scan'),patch.object(w.App,'poll'),patch.object(w.App,'start_logos'),patch.object(w.App,'refresh_system_volume'),patch.object(w,'PCPlayer'):
    root=tk.Tk(); a=w.App(root)
    a.pc.mute=False; a.pc.volume=25; a.select_pc()
    a.local_lookup.set(False)
    a.items=[(str(i),'Artist',i==2,str(i),'http://192.0.2.1/'+str(i) if i!=2 else '','Album',()) for i in range(4)]
    for i in range(4): a.tree.insert('','end',iid=str(i))
    a.tree.selection_set('1'); a.open_item(); root.update()
    assert a.dlna_track['index']==1
    a.home_next.invoke(); a.pc.start.assert_called_with('http://192.0.2.1/3')
    assert a.tree.selection()==('3',) and a.home_next.instate(['disabled'])
    a.toggle_full(); root.update(); win=a.full
    a.full_buttons['prev'].invoke(); assert a.dlna_track['index']==1 and a.full is win
    a.full_buttons['prev'].invoke(); assert a.full_buttons['prev'].instate(['disabled'])
    a.full_buttons['next'].invoke(); assert a.track.cget('text')=='1'
    a.exit_full(); a.open_mini(); root.update()
    a.mini_next.invoke(); assert a.track.cget('text')=='3'
    a.mini_prev.invoke(); assert a.track.cget('text')=='1'
    a.restore_main()
    items=a.items; a.items=[]
    a.media_key('next'); assert a.track.cget('text')=='3'
    a.transport('loopmode:0'); a.home_next.invoke(); assert a.track.cget('text')=='0'
    a.play_url(w.DANISH_RADIO[0][2]); assert a.dlna_track is None
    a.items=items; a.tree.selection_set('1')
    a.pc_mode=False; a.ip='192.0.2.2'; jobs=[]
    def finish():
        work,done,fail=jobs.pop(0); done(work())
    with patch.object(a,'submit',side_effect=lambda work,done,fail:jobs.append((work,done,fail))),patch.object(w,'checked',return_value='OK') as check,patch.object(a,'error'):
        a.open_item(); finish()
        a.home_next.invoke(); assert a.home_next.instate(['disabled'])
        finish(); check.assert_called_with(a.ip,'setPlayerCmd:play:http://192.0.2.1/3')
        a.home_prev.invoke(); jobs.pop()[2]('failure')
        assert a.track.cget('text')=='3' and a.home_prev.instate(['!disabled'])
        a.home_prev.invoke(); finish(); check.assert_called_with(a.ip,'setPlayerCmd:play:http://192.0.2.1/1')
    a.close()
print('DLNA previous/next, boundaries, repeat, nested folders, output change and failed WiiM command OK')
