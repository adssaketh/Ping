package com.ping.sms;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Runs the ORIGINAL Java code (PaddhuShare / PaddhuInbox, copied unchanged from android/) over inputs given on stdin,
 * so the Kotlin port can be proven identical to it. Lives in package com.ping.sms to reach the package-private smsId().
 * Input lines:  "D <base64 body>"            -> "<tx 0|1> <fd 0|1>"
 *               "I <base64 body> <millis>"   -> smsId(body, millis)
 *               "P <base64 sender>"          -> looksLikePhoneNumber 0|1
 */
public class GenJava {
    private static String dec(String b64) {
        if (b64.equals("-")) return ""; // "-" is not valid base64: marks the empty string
        return new String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8);
    }

    public static void main(String[] args) throws Exception {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        StringBuilder out = new StringBuilder();
        String line;
        while ((line = in.readLine()) != null) {
            if (line.isEmpty()) continue;
            String[] p = line.split(" ");
            switch (p[0]) {
                case "D": {
                    String body = p.length > 1 ? dec(p[1]) : "";
                    out.append(PaddhuShare.isTransactionSms(body) ? 1 : 0).append(' ')
                        .append(PaddhuShare.isFixedDepositSms(body) ? 1 : 0).append('\n');
                    break;
                }
                case "I": {
                    String body = p.length > 1 ? dec(p[1]) : "";
                    out.append(PaddhuInbox.smsId(body, Long.parseLong(p[2]))).append('\n');
                    break;
                }
                case "P": {
                    String s = p.length > 1 ? dec(p[1]) : null; // no token at all = null
                    out.append(PaddhuShare.looksLikePhoneNumber(s) ? 1 : 0).append('\n');
                    break;
                }
                default:
                    out.append("?\n");
            }
        }
        System.out.print(out);
    }
}
