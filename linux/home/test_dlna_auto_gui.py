import tempfile, tkinter as tk
from pathlib import Path
from unittest.mock import patch
import wiimhome as w

with tempfile.TemporaryDirectory() as tmp, patch.object(w,'CFG',Path(tmp)/'config'),patch.object(w.App,'scan'),patch.object(w.App,'poll'),patch.object(w.App,'start_logos'),patch.object(w.App,'refresh_system_volume'),patch.object(w,'PCPlayer'):
    root=tk.Tk(); a=w.App(root)
    a.pc.mute=False; a.pc.volume=25; a.select_pc(); a.local_lookup.set(False)
    a.items=[(str(i),'Artist',i==1,str(i),'http://192.0.2.1/'+str(i) if i!=1 else '','Album',()) for i in range(4)]
    for i in range(4): a.tree.insert('','end',iid=str(i))
    a.tree.selection_set('0'); a.open_item(); root.update()
    def end():
        a.pc.poll.return_value={'state':'stopped','ended':True}
        a.pc_refresh()
    def index(): return a.dlna_track['index']
    a.toggle_full(); win=a.full
    end(); assert index()==1 and a.full is win
    a.pc.start.assert_called_with('http://192.0.2.1/2')
    end(); assert index()==2
    end(); assert a.pc.start.call_count==3
    a.transport('loopmode:0'); end(); assert index()==0
    a.transport('loopmode:1'); end(); assert index()==0 and a.pc.start.call_count==5
    a.transport('loopmode:4'); a.transport('stop'); end(); assert index()==0
    a.exit_full()
    a.pc_mode=False; a.ip='192.0.2.2'; jobs=[]
    def finish():
        work,done,fail=jobs.pop(0); done(work())
    def status(state,pos=0,total=0):
        s=dict(status=state,curpos=pos,totlen=total,currentURI=a.dlna_track['url'] if state=='play' else 'Unknown')
        a.update_player(s,{})
    with patch.object(a,'submit',side_effect=lambda work,done=None,fail=None:jobs.append((work,done,fail))),patch.object(w,'checked',return_value='OK'):
        a.open_item(); finish()
        status('stop'); assert not jobs
        status('play',2000,180000); status('stop'); assert not jobs
        status('play',179000,180000); status('pause'); status('stop'); assert not jobs
        status('play',179000,180000); status('stop'); status('stop'); assert len(jobs)==1
        finish(); assert index()==1
        status('stop'); assert not jobs
        status('play'); status('stop'); assert not jobs
        status('stop'); finish(); assert index()==2
        status('play',59900,60000); status('stop'); assert not jobs
        a.transport('loopmode:0'); status('play',59900,60000); status('stop'); finish(); assert index()==0
        status('play',59900,60000); a.transport('stop'); finish()
        status('stop'); status('stop'); assert not jobs
    a.close()
print('DLNA automatic advance OK')
