package com.khabar.article;

import org.jsoup.Jsoup;

/**
 * Feed titles and excerpts often carry HTML. Store plain text only, so no
 * publisher markup (or script) ever reaches the apps, and cap the length.
 */
final class TextCleaner {

	private TextCleaner() {
	}

	static String plain(String html, int maxLength) {
		if (html == null) {
			return null;
		}
		String text = Jsoup.parse(html).text().replaceAll("\\s+", " ").strip();
		if (text.isEmpty()) {
			return null;
		}
		if (text.length() <= maxLength) {
			return text;
		}
		int cut = text.lastIndexOf(' ', maxLength - 1);
		return text.substring(0, cut > maxLength / 2 ? cut : maxLength - 1).strip() + "…";
	}

}
