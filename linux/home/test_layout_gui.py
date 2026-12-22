# SPDX-License-Identifier: GPL-3.0-or-later
import json, tempfile, tkinter as tk, unittest
from pathlib import Path
from unittest.mock import patch
import wiimhome as w
import i18n

class LayoutTest(unittest.TestCase):
    def test_sidebar_art_and_responsive_controls(self):
        for lang in ('da','en'):
            with self.subTest(lang=lang), tempfile.TemporaryDirectory() as t, patch.object(w,'CFG',Path(t)/'settings.json'), patch.object(w.App,'scan'), patch.object(w.App,'poll'):
                w.CFG.write_text(json.dumps({'language':lang}))
                root=tk.Tk(); app=w.App(root)
                errors=[]; root.report_callback_exception=lambda *args:errors.append(args)
                try:
                    app.show_station('NOVA'); app.set_playback('playing')
                    for width in (1200,1000,1200):
                        root.geometry(f'{width}x820'); root.update(); root.update_idletasks()
                        self.assertEqual(app.nav['home'].master.winfo_width(),240)
                        self.assertEqual((app.art.width(),app.art.height()),(328,328))
                        for widget in (app.play_button.master,app.vol.master):
                            self.assertGreaterEqual(widget.winfo_width(),widget.winfo_reqwidth())
                        self.assertEqual(str(app.play_button.master.pack_info()['in'])==str(app.track.master),width==1200)
                    app.set_playback('paused'); root.update_idletasks(); self.assertEqual(app.art.width(),328)
                    self.assertFalse(errors)
                finally:
                    for job in root.tk.splitlist(root.tk.call('after','info')): root.after_cancel(job)
                    app.close(); i18n.set_language('da')
if __name__=='__main__': unittest.main()
