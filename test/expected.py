# Prints the bytes openwithings' own code makes, to compare ours with.
import json
import withings_probe as wp, withings_scalesession as ss, struct
print(wp.frame(wp.CMD_STORED_MEASURE, wp.tlv(wp.T_STORED_ACTION, struct.pack(">Bb", 1, 0))).hex())
print(wp.sha1_answer(b"0123456789abcdef", "00:24:e4:00:00:01", "abcdefghijklmnopqrstuvwxyz012345").hex())
now = 1797886800
class F(float):
    pass
body = ('{"sessionid":"%08x-%08x","syp":{"utc":%d},"ctp":{"goff":3600,"dst":0,"ngoff":3600},"ind":{"stp":0,"fm":3,"ws":0,"tmp":11,"w":1},'
        '"sp":{"users":[{"id":12345678,"sn":"ABC","fn":"ABC","ht":1.70,"agt":40.5,"sx":0,"wt":80.00,"fm":3,"cr":%d,"att":0,"cs":"2,1"}]}}') % (now, 12345678, now, now)
json.loads(body)  # must be valid JSON
ss.session_string = lambda b: '{"status":0,"body":' + b + "}" + "\\0"
print("".join(m.hex() + "," for m in ss.session_messages(body)))
