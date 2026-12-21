package com.scalesync.app.protocol;

/** Turns a message into a line for the log you can share: everything except keys and the scale's secret. */
final class FrameLog {
    private FrameLog() { }

    static String line(String what, Wpp.Frame f) {
        StringBuilder s = new StringBuilder(what + ": " + (f.cmd == Wpp.ERROR ? "ERROR" : "answer " + f.cmd));
        for (Wpp.Tlv t : f.tlvs) {
            boolean secret = t.type == Wpp.T_PROBE_REPLY || t.type == Wpp.T_CHALLENGE || t.type == Wpp.T_ANSWER
                    || t.type == Wpp.T_ACCOUNT_KEY || t.type == Wpp.T_ADV_KEY;
            s.append(' ').append(t.type).append('=').append(secret ? "(hidden)" : Wpp.hex(t.value));
        }
        return s.toString();
    }
}
