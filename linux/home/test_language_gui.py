# SPDX-License-Identifier: GPL-3.0-or-later
import json, tempfile, tkinter as tk, unittest
from pathlib import Path
from unittest.mock import patch
import wiimhome as w
import i18n

class LanguageTest(unittest.TestCase):
    def test_language_persistence_and_controls(self):
        with tempfile.TemporaryDirectory() as folder, patch.object(w,'CFG',Path(folder)/'settings.json'), patch.object(w.App,'scan'), patch.object(w.App,'poll'), patch.object(w.messagebox,'showinfo'):
            root=tk.Tk(); app=w.App(root)
            self.assertIn('Hjem',app.nav['home'].cget('text'))
            app.language_choice.set('English'); app.apply_language()
            self.assertEqual(json.loads(w.CFG.read_text())['language'],'en')
            self.assertIn('Hjem',app.nav['home'].cget('text'))
            app.close()
            root=tk.Tk(); app=w.App(root)
            try:
                self.assertIn('Home',app.nav['home'].cget('text'))
                self.assertIn('Settings',app.nav['settings'].cget('text'))
                self.assertEqual(app.radio_country.get(),'All countries')
                self.assertEqual(len(app.fixed_radio.get_children()),51)
                app.radio_country.set('Sweden')
                self.assertEqual(len(app.fixed_radio.get_children()),6)
                self.assertEqual(app.fixed_radio.item(app.fixed_radio.get_children()[0],'values')[1],'Sweden')
                app.radio_search.set('classical'); self.assertEqual(len(app.fixed_radio.get_children()),1)
                app.reset_radio_filter(); self.assertEqual(len(app.fixed_radio.get_children()),51)
                app.device.set(i18n.tr(w.PC_OUTPUT)); app.choose_output(); self.assertTrue(app.pc_mode)
                app.set_playback('playing'); app.open_mini(); app.refresh_mini()
                self.assertIn('Playing',app.mini_status.cget('text'))
                app.restore_main(); app.language_choice.set('Dansk'); app.apply_language()
                self.assertEqual(json.loads(w.CFG.read_text())['language'],'da')
            finally: app.close(); i18n.set_language('da')

if __name__=='__main__': unittest.main()
