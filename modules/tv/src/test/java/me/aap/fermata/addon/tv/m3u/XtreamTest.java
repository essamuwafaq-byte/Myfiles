package me.aap.fermata.addon.tv.m3u;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class XtreamTest {
	@Test
	public void baseAcceptsWhatPeopleType() {
		assertEquals("http://tv.example.com:8080", Xtream.base("tv.example.com:8080"));
		assertEquals("http://tv.example.com:8080", Xtream.base(" http://tv.example.com:8080/ "));
		assertEquals("https://tv.example.com", Xtream.base("https://tv.example.com/get.php?username=a&password=b"));
	}

	@Test
	public void playlistAndEpg() {
		assertEquals("http://h:80/get.php?username=essa&password=p%40ss%261&type=m3u_plus&output=ts",
				Xtream.playlistUrl("h:80", "essa", "p@ss&1"));
		assertEquals("http://h:80/xmltv.php?username=essa&password=x", Xtream.epgUrl("http://h:80", " essa ", "x"));
	}

	@Test
	public void complete() {
		assertTrue(Xtream.isComplete("h", "u", "p"));
		assertFalse(Xtream.isComplete("h", "u", " "));
		assertFalse(Xtream.isComplete(null, "u", "p"));
	}
}
