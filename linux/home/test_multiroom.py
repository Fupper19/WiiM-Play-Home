import unittest
from unittest.mock import patch
import wiimhome as w

MASTER='192.168.1.10'; MINI='192.168.1.11'; PRO='192.168.1.12'
class MultiroomTests(unittest.TestCase):
    def setUp(self):
        self.members=set(); self.calls=[]
    def probe(self,ip):
        return {'project':'WiiM_Mini' if ip==MINI else 'WiiM_Pro','uuid':'uuid-'+ip.split('.')[-1], 'group':'1' if ip in self.members else '0','master_ip':MASTER if ip in self.members else ''}
    def api(self,ip,cmd):
        assert cmd in ('multiroom:getSlaveList','getSlaveList')
        members=sorted(self.members) if ip==MASTER else []
        return {'Slaves':str(len(members)), 'Slave_list':[{'Ip':addr,'Name':'WiiM '+addr,'Volume':'25'} for addr in members]}
    def checked(self,ip,cmd):
        self.calls.append((ip,cmd))
        if cmd.startswith('multiroom:JoinGroup:') or cmd.startswith('ConnectMasterAp:JoinGroupMaster:eth192.'):
            assert ip!=MASTER; self.members.add(ip)
        elif cmd=='multiroom:LeaveGroup': self.members.remove(ip)
        elif cmd=='multiroom:Ungroup': assert ip==MASTER; self.members.clear()
        return 'OK'
    def test_group_lifecycle(self):
        with patch.object(w,'probe',side_effect=self.probe),patch.object(w,'api',side_effect=self.api),patch.object(w,'checked',side_effect=self.checked):
            self.assertEqual(set(w.join_room(MASTER,MINI)),{MINI})
            self.assertEqual(self.calls[0],(MINI,'multiroom:JoinGroup:IP='+MASTER+':uuid=uuid-10'))
            self.assertEqual(set(w.join_room(MASTER,PRO)),{MINI,PRO})
            self.assertEqual(len(self.calls),2)
            w.join_room(MASTER,MINI); self.assertEqual(len(self.calls),2)
            self.assertTrue(w.group_state(MINI)['follower'])
            self.assertEqual(set(w.remove_room(MASTER,MINI)),{PRO})
            self.assertEqual(w.disband_rooms(MASTER),{})
            self.assertEqual(self.calls[-2:],[(MINI,'multiroom:LeaveGroup'),(MASTER,'multiroom:Ungroup')])
    def test_old_firmware_fallback(self):
        def checked(ip,cmd):
            if cmd.startswith('multiroom:JoinGroup:'): raise RuntimeError('unsupported')
            return self.checked(ip,cmd)
        def wait(ip,pred,timeout=15):
            members=w.group_members(ip); return members if pred(members) else None
        with patch.object(w,'probe',side_effect=self.probe),patch.object(w,'api',side_effect=self.api),patch.object(w,'checked',side_effect=checked),patch.object(w,'wait_group',side_effect=wait):
            self.assertIn(MINI,w.join_room(MASTER,MINI)); self.assertEqual(self.calls[0],(MINI,'ConnectMasterAp:JoinGroupMaster:eth'+MASTER+':wifi0.0.0.0'))
    def test_ack_is_not_confirmation(self):
        with patch.object(w,'probe',side_effect=self.probe),patch.object(w,'api',side_effect=self.api),patch.object(w,'checked',return_value='OK') as cmd,patch.object(w,'wait_group',return_value=None):
            with self.assertRaisesRegex(RuntimeError,'bekræftede ikke'): w.join_room(MASTER,MINI)
            self.assertEqual(cmd.call_count,3)
    def test_no_self_join(self):
        with patch.object(w,'checked') as cmd:
            with self.assertRaises(ValueError): w.join_room(MASTER,MASTER)
            cmd.assert_not_called()
    def test_refuse_follower_as_master(self):
        self.members.add(MINI)
        with patch.object(w,'probe',side_effect=self.probe),patch.object(w,'checked') as cmd:
            with self.assertRaisesRegex(RuntimeError,'hovedenhed'): w.join_room(MINI,PRO)
            cmd.assert_not_called()
    def test_bad_list_not_empty(self):
        with patch.object(w,'api',return_value={'status':'OK'}):
            with self.assertRaises(RuntimeError): w.group_members(MASTER)
    def test_list_fallback(self):
        with patch.object(w,'api',side_effect=['unknown command',{'slaves':0,'slave_list':[]}]) as api:
            self.assertEqual(w.group_members(MASTER),{}); self.assertEqual(api.call_args.args,(MASTER,'getSlaveList'))
if __name__=='__main__': unittest.main()
