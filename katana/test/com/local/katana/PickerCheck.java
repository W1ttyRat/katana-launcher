// Unit tests for Picker: headings follow their matches in a search, and only repeated names get a hint.
package com.local.katana;
import static org.junit.Assert.*;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
public class PickerCheck {
    @Test public void search() {
        Picker.Row clock = new Picker.Row("Clock", null), alarm = row("Alarm", "Clock Alarm"), world = row("World", "Clock World"), mail = new Picker.Row("Mail", null), inbox = row("Inbox", "Mail Inbox");
        List<Picker.Row> all = Arrays.asList(clock, alarm, world, mail, inbox);
        assertEquals(all, Picker.match(all, ""));
        assertEquals(Arrays.asList(clock, alarm, world), Picker.match(all, "clock")); // by app
        assertEquals(Arrays.asList(clock, world), Picker.match(all, "world"));         // one heading, only its match
        assertEquals(Arrays.asList(mail, inbox), Picker.match(all, "inbox"));          // no heading without a match
        assertTrue(Picker.match(all, "zqxj").isEmpty());
    }
    @Test public void hints() {
        assertArrayEquals(new String[] { "a.calendar", null, "b.calendar" }, Picker.hints(new String[] { "Calendar", "Mail", "Calendar" }, new String[] { "a.calendar", "a.mail", "b.calendar" }));
    }
    private static Picker.Row row(String title, String find) { return new Picker.Row(title, null, find, false, null, null); }
}
