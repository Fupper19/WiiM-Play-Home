import unittest
from unittest.mock import patch
import wiimhome as w
import ipaddress

MINI={'project':'WiiM_Mini','firmware':'Linkplay.4.6.1','DeviceName':'Stuen','uuid':'abc'}
class MiniRadioTests(unittest.TestCase):
    def test_http_fallback(self):
        with patch.dict(w.API_SCHEMES,{},clear=True),patch.object(w,'api_request',side_effect=[OSError('HTTPS unavailable'),MINI]) as req:
            self.assertEqual(w.probe('192.168.1.20'),MINI)
            self.assertEqual(w.API_SCHEMES['192.168.1.20'],'http')
            self.assertEqual([x.args[2] for x in req.call_args_list],['https','http'])
    def test_unknown_renderer_verified(self):
        d={'name':'Stuen','model':'A31','maker':'Generic','type':'urn:schemas-upnp-org:device:MediaRenderer:1','ip':'192.168.1.20','services':{}}
        with patch.dict(w.API_SCHEMES,{},clear=True),patch.object(w,'ssdp',return_value=['http://192.168.1.20/desc']) as sd,patch.object(w,'describe',return_value=[d]),patch.object(w,'probe',return_value=MINI):
            self.assertEqual(w.discover('MediaRenderer')[0]['model'],'WiiM_Mini')
            self.assertIn('ssdp:all',sd.call_args.args[0])
    def test_fallback_discovery(self):
        with patch.object(w,'ssdp',return_value=[]),patch.object(w,'scan_local',return_value=[{'ip':'192.168.1.20','name':'Mini'}]) as scan:
            self.assertEqual(w.discover('MediaRenderer')[0]['name'],'Mini'); scan.assert_called_once()
    def test_bounded_scan(self):
        iface=ipaddress.IPv4Interface('192.168.10.1/30')
        with patch.object(w,'local_interfaces',return_value=[iface]),patch.object(w.socket,'create_connection') as connect,patch.object(w,'probe',return_value=MINI),patch.object(w,'renderer_from_ip',return_value={'ip':'192.168.10.2'}):
            self.assertEqual(w.scan_local(),[{'ip':'192.168.10.2'}]); connect.assert_called_once_with(('192.168.10.2',443),timeout=.25)
    def test_station_metadata(self):
        for name,_,url in w.DANISH_RADIO:
            self.assertEqual(w.station_match({'currentURI':url},{}),name)
            self.assertEqual(w.station_match({}, {'stationName':name}),name)
            self.assertEqual(w.station_image(name).size,(164,164))
        self.assertIsNone(w.station_match({'Title':'Unknown song'},{}))
if __name__=='__main__': unittest.main()
