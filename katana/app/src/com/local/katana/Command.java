// Quick commands typed into the app list search: a timer, a calculation or a system settings page. Parsing only; LauncherActivity shows and runs them.
package com.local.katana;
import android.content.Intent;
import android.provider.AlarmClock;
import android.provider.Settings;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
class Command {
    private static final Pattern TIMER = Pattern.compile("timer (\\d{1,5}) ?(s|sec|m|min|h)?");
    private static final Pattern THOUSANDS = Pattern.compile("(?<![\\d.,])[1-9]\\d{0,2},\\d{3}(?!\\d)"); // "1,000" may mean 1000 or 1.000, so it gets no result

    final String label, copy; // copy: calculator result for the clipboard, else null
    final Intent open; // null for the calculator
    private Command(String label, String copy, Intent open) { this.label = label; this.copy = copy; this.open = open; }

    /** The command in folded search text, or null. */
    static Command of(String q) {
        int s = timer(q);
        if (s > 0) return new Command("Start timer: " + length(s), null,
                new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, s).putExtra(AlarmClock.EXTRA_SKIP_UI, true));
        String r = calc(q);
        if (r != null) return new Command("= " + r, r, null);
        String[] p = page(q);
        return p == null ? null : new Command("Open " + p[0], null, new Intent(p[1]));
    }

    /** Seconds in "timer 10" (minutes), "timer 30s" or "timer 2 h"; 0 if it is not a timer or longer than the 24 hours Android allows. */
    static int timer(String q) {
        Matcher m = TIMER.matcher(q);
        if (!m.matches()) return 0;
        String u = m.group(2) == null ? "m" : m.group(2);
        int s = Integer.parseInt(m.group(1)) * (u.startsWith("s") ? 1 : u.startsWith("m") ? 60 : 3600);
        return s <= 86400 ? s : 0;
    }

    static String length(int s) {
        return ((s >= 3600 ? s / 3600 + " h " : "") + (s / 60 % 60 > 0 ? s / 60 % 60 + " min " : "") + (s % 60 > 0 ? s % 60 + " s" : "")).trim();
    }

    /** Name and intent action of a system settings page, or null. Normal apps may not switch these themselves. */
    static String[] page(String q) {
        switch (q) {
            case "wifi": case "wi-fi": return new String[] { "Wi-Fi", Settings.Panel.ACTION_WIFI };
            case "internet": return new String[] { "internet", Settings.Panel.ACTION_INTERNET_CONNECTIVITY };
            case "volume": return new String[] { "volume", Settings.Panel.ACTION_VOLUME };
            case "nfc": return new String[] { "NFC", Settings.Panel.ACTION_NFC };
            case "bluetooth": return new String[] { "Bluetooth settings", Settings.ACTION_BLUETOOTH_SETTINGS };
            case "airplane": case "airplane mode": return new String[] { "airplane mode settings", Settings.ACTION_AIRPLANE_MODE_SETTINGS };
            case "location": return new String[] { "location settings", Settings.ACTION_LOCATION_SOURCE_SETTINGS };
            case "display": return new String[] { "display settings", Settings.ACTION_DISPLAY_SETTINGS };
            case "sound": return new String[] { "sound settings", Settings.ACTION_SOUND_SETTINGS };
            case "battery": return new String[] { "battery settings", Intent.ACTION_POWER_USAGE_SUMMARY };
            default: return null;
        }
    }

    /** Result of a sum with + - * / and brackets, or null if it is not one, is unfinished or divides by zero. */
    static String calc(String q) {
        if (THOUSANDS.matcher(q).find()) return null;
        q = q.replace('×', '*').replace('÷', '/').replace('−', '-').replace(',', '.');
        // the length limit keeps nested brackets from overflowing the stack; a plain number may be an app name, like 2048
        if (q.length() > 100 || !q.matches("[\\d.+\\-*/() ]+") || q.matches(".*[\\d.] +[\\d.].*") || !q.matches(".*[\\d.)] *[-+*/].*")) return null;
        try {
            Sum s = new Sum(q.replace(" ", ""));
            BigDecimal r = s.sum();
            if (s.i < s.q.length()) return null;
            r = r.round(new MathContext(15)).stripTrailingZeros();
            int digits = r.precision() - r.scale(); // before the decimal point
            return digits > -9 && digits <= 15 ? r.toPlainString() : r.toString();
        } catch (ArithmeticException | NumberFormatException e) { return null; } // divided by zero; a number is missing or broken
    }

    private static class Sum {
        final String q;
        int i;
        Sum(String q) { this.q = q; }
        private boolean eat(char c) { if (i < q.length() && q.charAt(i) == c) { i++; return true; } return false; }
        BigDecimal sum() {
            BigDecimal r = product();
            while (true) {
                if (eat('+')) r = r.add(product());
                else if (eat('-')) r = r.subtract(product());
                else return r;
            }
        }
        private BigDecimal product() {
            BigDecimal r = value();
            while (true) {
                if (eat('*')) r = r.multiply(value());
                else if (eat('/')) r = r.divide(value(), MathContext.DECIMAL128);
                else return r;
            }
        }
        private BigDecimal value() {
            if (eat('-')) return value().negate();
            if (eat('(')) {
                BigDecimal r = sum();
                if (!eat(')')) throw new NumberFormatException();
                return r;
            }
            int from = i;
            while (i < q.length() && (Character.isDigit(q.charAt(i)) || q.charAt(i) == '.')) i++;
            return new BigDecimal(q.substring(from, i)); // throws when empty
        }
    }
}
