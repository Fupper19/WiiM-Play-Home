from pathlib import Path
from unittest.mock import patch
import tempfile,tkinter as tk
from PIL import Image
import wiimhome as w
with tempfile.TemporaryDirectory() as tmp, patch.object(w,'CFG',Path(tmp)/'config'),patch.object(w.App,'scan'),patch.object(w.App,'poll'),patch.object(w.App,'start_logos'),patch.object(w.App,'refresh_system_volume'),patch.object(w,'PCPlayer'):
    root=tk.Tk(); app=w.App(root); root.geometry('1200x850+0+0')
    app.pc.mute=False; app.pc.volume=25; app.select_pc()
    paths=[]
    for i in range(3):
        path=Path(tmp)/str(i)/'audio.mp3'; path.parent.mkdir(); path.write_bytes(b'demo'); paths.append(path)
    Image.new('RGB',(800,800),'blue').save(paths[0].parent/'cover.png')
    app.set_local_files(paths); app.local_tree.selection_set('0'); app.show_page('local')
    jobs=[]
    with patch.object(app,'submit',side_effect=lambda work,done,fail:jobs.append((work,done))),patch.object(w.nowplaying,'lookup',return_value=Image.new('RGB',(300,300),'red')) as lookup:
        app.play_local(True)
        work,done=jobs.pop(); done(work())
        assert app.current_page=='home' and app.art.width()==390
        app.pc.poll.return_value={'state':'playing','metadata':{'artist':'Band','title':'Tune'}}
        app.pc_refresh(); assert not jobs
        for width in (1000,1200):
            root.geometry(f'{width}x850'); root.update()
            assert app.vol.winfo_ismapped() and app.cover.winfo_width()>=390
        app.toggle_full(); root.update(); root.after(240,root.quit); root.mainloop()
        assert app.full_logo.width()>390
        app.exit_full()
        app.pc_step(1); work,done=jobs.pop(); done(work()); app.pc_refresh()
        work,late=jobs.pop(); result=work(); lookup.assert_called_once_with('Band','Tune')
        app.pc_step(1); late(result); assert app.art is None
        work,done=jobs.pop(); done(work()); app.pc_refresh()
        work,done=jobs.pop(); done(work()); assert app.art.width()==390
        app.local_lookup.set(False); app.toggle_local_lookup()
        app.pc_step(-1); work,done=jobs.pop(); done(work()); app.pc_refresh(); assert not jobs
        app.play_url(w.DANISH_RADIO[0][2]); root.update()
        assert app.art.width()==328 and app.pc_art_image is None
    app.close()
print('PC music covers, fullscreen, stale replies, local priority, radio OK')
