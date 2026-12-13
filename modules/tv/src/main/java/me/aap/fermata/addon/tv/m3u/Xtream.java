package me.aap.fermata.addon.tv.m3u;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/**
 * Xtream Codes login -> playlist and EPG addresses. Xtream servers give the whole channel list as M3U at
 * {@code /get.php} and the TV guide at {@code /xmltv.php}, so a login becomes an ordinary M3U TV source.
 * Pure Java, covered by XtreamTest.
 */
public final class Xtream {
	private Xtream() {}

	/** Login is complete: server, user name and password are all filled in. */
	public static boolean isComplete(String server, String user, String pass) {
		return !blank(server) && !blank(user) && !blank(pass);
	}

	/**
	 * Server address as typed ("host:8080", "http://host:8080/", or a full get.php link) to
	 * "scheme://host:port" without a trailing slash or path.
	 */
	public static String base(String server) {
		String s = server.trim();
		if (!s.startsWith("http://") && !s.startsWith("https://")) s = "http://" + s;
		int path = s.indexOf('/', s.indexOf("://") + 3);
		if (path != -1) s = s.substring(0, path);
		return s;
	}

	public static String playlistUrl(String server, String user, String pass) {
		return base(server) + "/get.php?username=" + enc(user) + "&password=" + enc(pass) + "&type=m3u_plus&output=ts";
	}

	public static String epgUrl(String server, String user, String pass) {
		return base(server) + "/xmltv.php?username=" + enc(user) + "&password=" + enc(pass);
	}

	private static String enc(String s) {
		try {
			return URLEncoder.encode(s.trim(), "UTF-8");
		} catch (UnsupportedEncodingException e) {
			throw new IllegalStateException(e);
		}
	}

	private static boolean blank(String s) {
		return (s == null) || s.trim().isEmpty();
	}
}
