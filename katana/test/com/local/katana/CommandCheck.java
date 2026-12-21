// Unit tests for search commands: timer lengths, calculator results, settings pages, and text that must stay a plain search.
package com.local.katana;
import static org.junit.Assert.*;
import org.junit.Test;
public class CommandCheck {
    @Test public void timer() {
        assertEquals(600, Command.timer("timer 10"));
        assertEquals(30, Command.timer("timer 30s"));
        assertEquals(7200, Command.timer("timer 2 h"));
        assertEquals(86400, Command.timer("timer 24h"));
        for (String q : new String[] { "timer", "timer 0", "timer 25h", "timer 99999h", "timer 999999", "timer -5", "timer x", "mytimer 10" }) assertEquals(q, 0, Command.timer(q));
        assertEquals("1 h 30 min", Command.length(5400));
        assertEquals("1 min 30 s", Command.length(90));
    }
    @Test public void calc() {
        assertEquals("96", Command.calc("12*8"));
        assertEquals("14", Command.calc("2 + 3 × 4"));
        assertEquals("-20", Command.calc("-(2+3)*4"));
        assertEquals("1", Command.calc("5-2-2"));
        assertEquals("0.3", Command.calc("0,1+0.2"));
        assertEquals("1.125", Command.calc("0,125+1"));
        assertEquals("3.5", Command.calc("1,25+2,25"));
        assertEquals("1001.125", Command.calc("1000,125+1"));
        assertEquals("1", Command.calc("1/3*3"));
        assertEquals("100", Command.calc("10*10"));
        assertEquals("0", Command.calc("5-5"));
        assertEquals("1E+20", Command.calc("10000000000*10000000000"));
    }
    @Test public void notCalc() {
        for (String q : new String[] { "", "12/0", "1/(2-2)", "12*", "*8", "2048", "-5", "1.2.3+1", ".+1", "(1+2", "1+2)", "()", "2(3+1)", "1 2+3", "1,000+5", "5+12,000", "1,000,000+1", "a+b", "c++",
                "1+" + "(".repeat(5000) }) assertNull(q, Command.calc(q));
    }
    @Test public void page() {
        assertEquals("Wi-Fi", Command.page("wifi")[0]);
        assertNull(Command.page("wif"));
        assertNull(Command.page(""));
    }
}
