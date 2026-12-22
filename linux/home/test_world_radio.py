import unittest
from unittest.mock import patch
import wiimhome as w

class WorldRadioTests(unittest.TestCase):
    def test_country_filters(self):
        self.assertEqual(len(w.find_radio(country='Danmark')),19)
        self.assertEqual(len(w.find_radio(country='Udlandet')),32)
        self.assertEqual(len(w.find_radio()),51)
        self.assertEqual([x[1] for x in w.find_radio('jazz','Schweiz')],['Radio Swiss Jazz'])
        self.assertEqual(len(w.find_radio('Sverige')),6)
        self.assertEqual(w.find_radio('NOVA','Tyskland'),[])
    def test_all_station_artwork_and_metadata(self):
        for name,_,url in w.RADIO_CATALOG:
            self.assertEqual(w.station_match({'currentURI':url},{}),name)
            self.assertEqual(w.station_match({}, {'stationName':name}),name)
            self.assertEqual(w.station_image(name,28).size,(28,28))
        self.assertEqual(w.radio_description('SR P1'),'Radio • Sverige')
    def test_existing_indexes(self):
        self.assertEqual(w.RADIO_CATALOG[:19],w.DANISH_RADIO)
        self.assertEqual(len(set(w.STATION_COUNTRY)),51)
    def test_logo_country_filter(self):
        import json
        name,_,url=w.WORLD_RADIO['SE'][0]
        row={'countrycode':'DK','url':url,'favicon':'https://example.org/logo.png'}
        with patch.object(w,'fetch',return_value=json.dumps([row]).encode()),patch.object(w.socket,'getaddrinfo') as dns:
            with self.assertRaises(ValueError): w.public_logo_for_station(name,url)
            dns.assert_not_called()
if __name__=='__main__': unittest.main()
