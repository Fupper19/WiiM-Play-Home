from pathlib import Path
from unittest.mock import patch
import tempfile,tkinter as tk
import wiimhome as w
with tempfile.TemporaryDirectory() as tmp, patch.object(w,'CFG',Path(tmp)/'config'),patch.object(w.App,'scan'),patch.object(w.App,'poll'),patch.object(w.App,'start_logos'),patch.object(w.App,'refresh_system_volume'),patch.object(w,'PCPlayer'):
    root=tk.Tk(); a=w.App(root)
    a.pc.mute=False; a.pc.volume=25; a.select_pc()
    paths=[Path(tmp)/f'track{i}.mp3' for i in range(2)]
    for p in paths: p.write_bytes(b'demo')
    a.set_local_files(paths); a.local_tree.selection_set('0'); a.play_local(True)
    a.toggle_full(); root.update()
    win=a.full; b=a.full_buttons
    assert b['next'].winfo_ismapped() and b['stop'].winfo_ismapped()
    assert b['prev'].instate(['disabled'])
    b['next'].invoke(); root.update()
    a.pc.start.assert_called_with(paths[1])
    assert a.full is win and b['next'].instate(['disabled'])
    b['stop'].invoke(); a.pc.stop.assert_called()
    assert a.full is win and a.playback=='stopped' and a.wave_timer is None
    a.pc.process=None
    b['onepause'].invoke(); assert a.playback=='buffering'
    b['prev'].invoke(); a.pc.start.assert_called_with(paths[0])
    a.play_url(w.DANISH_RADIO[0][2]); a.update_full_buttons()
    assert b['next'].instate(['disabled']) and b['stop'].instate(['!disabled'])
    b['stop'].invoke(); assert a.playback=='stopped'
    a.exit_full(); a.close()
print('Fullscreen controls OK')
