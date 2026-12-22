"""Regression scenarios for local continuation, without physical WiiM hardware."""
import tempfile, tkinter as tk, unittest, wave
from pathlib import Path
from unittest.mock import patch
import wiimhome as w
from local_music import duration_ms

class AutoContinueTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory(); self.addCleanup(self.temp.cleanup)
        folder=Path(self.temp.name)
        for p in (patch.object(w,'CFG',folder/'settings.json'),patch.object(w.App,'scan'),patch.object(w.App,'poll'),patch.object(w,'route_address',return_value='127.0.0.1'),patch.object(w,'checked',return_value='OK')):
            p.start(); self.addCleanup(p.stop)
        self.root=tk.Tk(); self.app=w.App(self.root); self.addCleanup(self.app.close)
        self.a=folder/'first.mp3'; self.a.write_bytes(b'abc'); self.b=folder/'second.mp3'; self.b.write_bytes(b'def'); self.app.set_local_files([self.a,self.b]); self.app.local_tree.selection_set('0'); self.app.ip='192.168.1.20'
        self.jobs=[]; self.app.submit=lambda work,done=None,fail=None:self.jobs.append((work,done,fail))
    def finish(self):
        work,done,fail=self.jobs.pop(0); result=work()
        if done: done(result)
    def start(self):
        self.app.play_local(True); self.finish(); return self.app.local_urls[0]
    def update(self,**status): self.app.update_player(status,{})
    def assert_next(self):
        self.assertEqual(len(self.jobs),1); self.finish(); self.assertEqual(self.app.local_index,1)
    def test_default_button(self):
        self.app.show_page('local')
        def walk(widget):
            for x in widget.winfo_children():
                yield x; yield from walk(x)
        button=next(x for x in walk(self.app.pages['local']) if isinstance(x,w.ttk.Button) and x.cget('text')=='▶ Afspil fra valgt')
        button.invoke(); self.finish(); self.assertTrue(self.app.local_auto)
    def test_missing_uri_and_reset_times(self):
        uri=self.start(); self.update(status='play',currentURI=uri,curpos='93000',totlen='100000')
        self.update(status='stop',currentURI='Unknown',curpos='0',totlen='0'); self.assert_next()
    def test_no_duration(self):
        uri=self.start(); self.update(status='play',currentURI=uri,curpos='12000',totlen='0')
        self.update(status='stop'); self.assertFalse(self.jobs)
        self.update(status='stop'); self.assert_next()
    def test_file_duration_and_elapsed(self):
        uri=self.start(); self.app.local_duration=100000
        self.update(status='play',currentURI=uri,curpos='0',totlen='0'); self.app.local_elapsed=97000
        self.update(status='stop'); self.assert_next()
    def test_early_stop_no_restart(self):
        uri=self.start(); self.update(status='play',currentURI=uri,curpos='20000',totlen='100000')
        self.update(status='stop'); self.update(status='stop'); self.assertFalse(self.jobs)
    def test_manual_stop_no_restart(self):
        uri=self.start(); self.update(status='play',currentURI=uri,curpos='98000',totlen='100000')
        self.app.transport('stop'); self.finish(); self.update(status='stop'); self.update(status='stop'); self.assertFalse(self.jobs)
    def test_paused_no_restart(self):
        uri=self.start(); self.update(status='play',currentURI=uri,curpos='98000',totlen='100000')
        self.update(status='pause'); self.update(status='stop'); self.assertFalse(self.jobs)
    def test_external_source(self):
        uri=self.start(); self.update(status='play',currentURI=uri,curpos='98000',totlen='100000'); self.app.local_grace=0
        self.update(status='play',currentURI='http://elsewhere.test/music.mp3'); self.assertIsNone(self.app.local_index); self.assertFalse(self.jobs)
    def test_last_track_does_not_repeat(self):
        self.start(); self.app.transport('next'); self.finish(); uri=self.app.local_urls[1]
        self.update(status='play',currentURI=uri,curpos='98000',totlen='100000'); self.update(status='stop'); self.update(status='stop'); self.assertFalse(self.jobs)
    def test_file_duration(self):
        p=Path(self.temp.name)/'sample.wav'
        with wave.open(str(p),'wb') as f:
            f.setnchannels(1); f.setsampwidth(2); f.setframerate(8000); f.writeframes(bytes(16000))
        self.assertEqual(duration_ms(p),1000)

if __name__=='__main__': unittest.main()
