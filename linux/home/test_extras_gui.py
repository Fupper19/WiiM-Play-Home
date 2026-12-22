# SPDX-License-Identifier: GPL-3.0-or-later
import tempfile, tkinter as tk, unittest, json
from pathlib import Path
from unittest.mock import patch
from PIL import Image
import wiimhome as w
import i18n

class ExtrasGuiTest(unittest.TestCase):
    def test_new_controls(self):
        with tempfile.TemporaryDirectory() as t, patch.object(w,'CFG',Path(t)/'cfg.json'), patch.object(w.App,'scan'), patch.object(w.App,'poll'):
            w.CFG.write_text(json.dumps({'language':'de','theme':'blue'})); root=tk.Tk(); app=w.App(root)
            try:
                self.assertIn('Startseite',app.nav['home'].cget('text')); self.assertEqual(app.accent,'#69baff'); self.assertEqual(app.theme_choice.current(),1)
                path=Path(t)/'song.mp3'; path.touch(); Image.new('RGB',(400,400),'red').save(Path(t)/'cover.png')
                with patch.object(app,'submit',side_effect=lambda work,done,fail=None:done(work())):
                    app.drop_music(root.tk.call('list',str(path))); self.assertEqual(app.local_files,[path]); app.local_queue=[path]; app.local_index=0; app.show_local_cover(path); self.assertEqual(app.art.width(),328)
                with patch.object(app,'transport') as call: app.media_key('next'); call.assert_called_once_with('next')
                app.playlist_dialog(); root.update_idletasks(); self.assertTrue(any(isinstance(x,tk.Toplevel) for x in root.winfo_children()))
                backup=Path(t)/'radio.json'; app.cfg['radio']=[['Example','https://example.org/radio']]
                with patch.object(w.filedialog,'asksaveasfilename',return_value=str(backup)): app.export_radio()
                app.cfg['radio']=[]
                with patch.object(w.filedialog,'askopenfilename',return_value=str(backup)): app.import_radio()
                self.assertEqual(app.cfg['radio'],[['Example','https://example.org/radio']]); self.assertEqual(len(app.rlist.get_children()),1)
            finally:
                for job in root.tk.splitlist(root.tk.call('after','info')): root.after_cancel(job)
                app.close(); i18n.set_language('da')
if __name__=='__main__': unittest.main()
