import tempfile, tkinter as tk
from unittest.mock import patch
from pathlib import Path
import wiimhome as w
with tempfile.TemporaryDirectory() as td, patch.object(w,'CFG',Path(td)/'settings.json'),patch.object(w.App,'scan'),patch.object(w.App,'poll'),patch.object(w.App,'start_logos'):
    root=tk.Tk(); errors=[];root.report_callback_exception=lambda *args:errors.append(str(args[1]))
    a=w.App(root);root.update()
    a.ip='192.168.1.9'; slave='192.168.1.10'
    a.update_player({'status':'play','vol':25},{})
    for i in [4,5,0,4]:
        a.graph_box.current(i);a.graph_box.event_generate('<<ComboboxSelected>>');root.update()
        assert bool(a.wave.find_withtag('plate'))==(i>=4)
    a.show_page('sound'); a.step_box.set('5');a.step_setting(True)
    assert a.cfg['volume_steps'][a.ip]==5
    with patch.object(a,'submit',side_effect=lambda work,done,fail=None:done(work())),patch.object(w,'group_state',return_value={'members':{slave:{}},'follower':False}),patch.object(w,'api',side_effect=lambda addr,cmd:{'vol':45 if addr==slave else 20}):
        a.room_mixer();root.update()
        top=next(x for x in root.winfo_children() if isinstance(x,tk.Toplevel) and x.title()==w.tr('Lydstyrke i hvert rum'))
        bars=[b for row in top.winfo_children() for b in row.winfo_children() if isinstance(b,tk.Scale)]
        assert len(bars)==3
        bars[0].set(55); bars[0].event_generate('<ButtonRelease-1>');root.update()
        assert [x.get() for x in bars]==[55,30,55]
        top.destroy()
    for idx,mode in enumerate(('live','demo','off','live')):
        a.spectrum_box.current(idx%3); a.spectrum_box.event_generate('<<ComboboxSelected>>'); root.update()
        assert a.cfg['spectrum_mode']==mode
        assert bool(a.wave.winfo_manager())==(mode!='off')
    a.show_page('home');root.update()
    assert not errors,errors
    a.close()
print('VU, group mixer, per-device step OK')
