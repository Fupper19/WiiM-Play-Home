import json, socket, threading, unittest
from unittest.mock import patch, Mock
from pc_player import PCPlayer

class BackendTests(unittest.TestCase):
    def test_missing_player(self):
        with patch('pc_player.shutil.which',return_value=None):
            with self.assertRaises(RuntimeError): PCPlayer().start('file.mp3')
    def test_ipc_roundtrip_and_eof(self):
        p=PCPlayer(); self.addCleanup(p.stop)
        proc=Mock(); proc.poll.return_value=None
        with patch('pc_player.shutil.which',return_value='/usr/bin/mpv'), patch('pc_player.subprocess.Popen',return_value=proc) as launch:
            p.start('/tmp/music file.wav')
            self.assertEqual(launch.call_args.args[0][-2:],['--','/tmp/music file.wav'])
        server=socket.socket(socket.AF_UNIX,socket.SOCK_STREAM); self.addCleanup(server.close); server.bind(p.address); server.listen(1)
        captured=[]
        def serve():
            conn,_=server.accept()
            with conn,conn.makefile('rb') as f:
                for _ in range(10):
                    q=json.loads(f.readline()); captured.append(q['command']); key=q['command'][1]; result={'request_id':q['request_id'],'error':'success','data':{'core-idle':False,'pause':False,'time-pos':2.5,'duration':5}.get(key)}; conn.sendall(json.dumps(result).encode()+b'\n')
        thread=threading.Thread(target=serve,daemon=True); thread.start()
        p.set('volume',41); result=p.poll(); thread.join(1)
        self.assertIn(['set_property','volume',41],captured); self.assertEqual(result['state'],'playing'); self.assertEqual(result['time-pos'],2.5); self.assertFalse(p.pending)
        proc.poll.return_value=0; self.assertTrue(p.poll()['ended']); self.assertIsNone(p.process)
    def test_error_exit(self):
        p=PCPlayer(); p.process=Mock(); p.process.poll.return_value=2
        result=p.poll(); self.assertFalse(result['ended']); self.assertIn('kode 2',result['error'])

if __name__=='__main__': unittest.main()
