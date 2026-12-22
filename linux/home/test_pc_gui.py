import tempfile, tkinter as tk, unittest
from pathlib import Path
from unittest.mock import patch, Mock
import wiimhome as w

class PCTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory(); self.addCleanup(self.temp.cleanup)
        folder=Path(self.temp.name)
        for p in (patch.object(w,'CFG',folder/'settings.json'),patch.object(w.App,'scan'),patch.object(w.App,'poll'),patch.object(w,'PCPlayer')):
            p.start(); self.addCleanup(p.stop)
        self.root=tk.Tk(); self.app=w.App(self.root); self.addCleanup(self.app.close)
        self.pc=self.app.pc; self.pc.mute=False; self.pc.paused=False; self.pc.volume=35; self.pc.process=None
        self.pc.start.side_effect=lambda source:setattr(self.pc,'process',object()); self.pc.stop.side_effect=lambda:setattr(self.pc,'process',None)
        self.a=folder/'first.mp3'; self.a.write_bytes(b'abc'); self.b=folder/'second.mp3'; self.b.write_bytes(b'def'); self.app.set_local_files([self.a,self.b]); self.app.local_tree.selection_set('0')
        self.app.device.set(w.PC_OUTPUT); self.app.choose_output()
    def start(self): self.app.play_local(True)
    def test_select_and_discovery(self):
        self.assertTrue(self.app.pc_mode); self.assertIsNone(self.app.ip); self.assertIn(w.PC_OUTPUT,self.app.device['values']); self.assertTrue(self.app.vol.instate(['!disabled']))
        self.app.found([{'name':'Mini','ip':'192.168.1.20'}]); self.assertTrue(self.app.pc_mode); self.assertEqual(self.app.device.get(),w.PC_OUTPUT)
        self.assertIn('Mini • 192.168.1.20',self.app.device['values'])
    def test_local_next_and_eof(self):
        self.start(); self.pc.start.assert_called_with(self.a)
        self.pc.poll.return_value={'state':'playing','duration':30,'time-pos':5}; self.app.pc_refresh(); self.assertEqual(self.app.playback,'playing')
        self.pc.poll.return_value={'state':'stopped','ended':True}; self.app.pc_refresh(); self.pc.start.assert_called_with(self.b); self.assertEqual(self.app.local_index,1)
        self.app.pc_refresh(); self.assertEqual(self.pc.start.call_count,2)
        self.app.transport('prev'); self.pc.start.assert_called_with(self.a)
    def test_stop_pause_and_volume(self):
        self.start(); self.app.transport('onepause'); self.pc.set.assert_called_with('pause',True)
        self.app.transport('mute:1'); self.pc.set.assert_called_with('mute',True)
        self.app.change_volume(42); self.pc.set.assert_called_with('volume',42)
        self.app.transport('stop'); self.app.pc_refresh(); self.assertEqual(self.pc.start.call_count,1)
    def test_radio(self):
        self.app.play_url(w.DANISH_RADIO[0][2]); self.pc.start.assert_called_with(w.DANISH_RADIO[0][2]); self.assertEqual(self.app.track.cget('text'),'DR P1')
        self.pc.poll.return_value={'state':'playing'}; self.app.pc_refresh(); self.assertEqual(self.app.active_station,'DR P1')
    def test_mini(self):
        self.start(); self.app.open_mini(); self.app.refresh_mini(); self.assertTrue(self.app.mini_next.instate(['!disabled'])); self.app.mini_next.invoke(); self.pc.start.assert_called_with(self.b); self.app.restore_main()
    def test_switch_wiim(self):
        self.start(); self.app.devices['Mini']='192.168.1.20'; self.app.device.set('Mini')
        with patch.object(self.app,'refresh_settings'): self.app.choose_output()
        self.assertFalse(self.app.pc_mode); self.assertIsNone(self.pc.process); self.assertEqual(self.app.ip,'192.168.1.20')

if __name__=='__main__': unittest.main()
